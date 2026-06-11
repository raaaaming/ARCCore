package kr.acda.arccore.loader.loader

import kr.acda.arccore.api.ArcAPI
import kr.acda.arccore.api.module.ClassLoaderHolder
import kr.acda.arccore.api.module.ModuleContainer
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleDescription
import kr.acda.arccore.loader.ModuleClassLoader
import kr.acda.arccore.loader.classloader.ClassLoaderStrategy
import kr.acda.arccore.loader.classloader.ModuleClassVisibility
import kr.acda.arccore.loader.classloader.SharedClassFilter
import kr.acda.arccore.loader.library.LibraryResolver
import kr.acda.arccore.loader.loader.exception.CircularDependencyException
import kr.acda.arccore.loader.loader.exception.DuplicateModuleException
import kr.acda.arccore.loader.loader.exception.ModuleInstantiationException
import kr.acda.arccore.loader.metadata.ModuleMetadataReader
import kr.acda.arccore.loader.metadata.exception.MetadataException
import java.net.URL
import java.nio.file.Path
import java.util.logging.Logger

class ModuleLoadPipeline(
    private val arcAPI: ArcAPI,
    private val metadataReader: ModuleMetadataReader,
    private val parentClassLoader: ClassLoader,
    private val modulesDataFolder: Path,
    private val registry: ModuleRegistry,
    private val contextFactory: ModuleContextFactory = SimpleModuleContextFactory(),
    private val pluginClassLoaderResolver: (String) -> ClassLoader? = { null },
    private val libraryResolver: LibraryResolver? = null
) {
    private val log = Logger.getLogger(ModuleLoadPipeline::class.java.name)
    private val discovery = ModuleDiscovery()
    private val instantiation = ModuleInstantiation()

    fun loadAll(directory: Path): List<ModuleLoadResult> {
        discovery.ensureModulesDirectory(directory)
        val jarFiles = discovery.discover(directory)
        if (jarFiles.isEmpty()) {
            log.info("No module jars found in $directory")
            return emptyList()
        }
        log.info("Discovered ${jarFiles.size} module jar(s) in $directory")

        val results = mutableListOf<ModuleLoadResult>()

        // Phase 1: read metadata for every jar before loading anything, so the
        // full dependency graph is known up front.
        val pending = mutableListOf<PendingModule>()
        for (jarPath in jarFiles) {
            val fileName = jarPath.fileName.toString()
            val description: ModuleDescription = try {
                metadataReader.read(jarPath)
            } catch (e: MetadataException) {
                log.severe("Metadata error in $fileName: ${e.message}")
                results.add(ModuleLoadResult.Failure(jarPath, e))
                continue
            } catch (e: Exception) {
                log.severe("Unexpected error reading metadata from $fileName: ${e.message}")
                results.add(ModuleLoadResult.Failure(jarPath, e))
                continue
            }
            pending.add(PendingModule(jarPath, fileName, description))
        }

        // Phase 1.5: when several jars declare the same module id, keep the one with
        // the highest version (ties broken by discovery / filename order) and reject
        // the rest with DuplicateModuleException. Resolving the collision here — rather
        // than relying on the registry check during load — makes the outcome
        // deterministic and independent of whether the winning module loads successfully.
        val deduplicated = mutableListOf<PendingModule>()
        for ((id, candidates) in pending.groupBy { it.description.id }) {
            if (candidates.size == 1) {
                deduplicated.add(candidates.first())
                continue
            }

            val winner = candidates.maxByOrNull { it.description.version }!!
            val losers = candidates.filter { it !== winner }

            log.warning(
                "Duplicate module id '$id' declared by ${candidates.size} jars " +
                    "${candidates.map { it.fileName }}; keeping highest version " +
                    "${winner.description.version} from '${winner.fileName}', " +
                    "rejecting ${losers.map { it.fileName }}"
            )

            deduplicated.add(winner)
            for (loser in losers) {
                val error = DuplicateModuleException(
                    moduleId = id,
                    existingJar = winner.fileName,
                    duplicateJar = loser.fileName
                )
                results.add(ModuleLoadResult.Failure(loser.jarPath, error, id))
            }
        }

        // Phase 2: order modules so each one loads after the dependencies it
        // declares (and that are present in this batch). Cyclic modules fail.
        val (sorted, cyclic) = topologicalSort(deduplicated)

        if (cyclic.isNotEmpty()) {
            val cyclicIds = cyclic.map { it.description.id }.distinct().sorted()
            log.severe("Circular dependency detected among modules: $cyclicIds; they will not be loaded")
            for (module in cyclic) {
                results.add(
                    ModuleLoadResult.Failure(
                        module.jarPath,
                        CircularDependencyException(cyclicIds),
                        module.description.id
                    )
                )
            }
        }

        // Phase 3: load in dependency order so each module's ClassLoader can be
        // wired to the already-loaded ClassLoaders of its dependencies.
        for (module in sorted) {
            results.add(loadResolved(module.jarPath, module.fileName, module.description))
        }

        return results
    }

    /**
     * Orders [pending] so each module loads after its hard dependencies that are
     * present in this batch; modules in a dependency cycle are returned separately so
     * the caller can fail them. See [ModuleDependencySorter] for the algorithm and
     * tie-breaking rules.
     */
    private fun topologicalSort(pending: List<PendingModule>): TopoSortResult {
        val result = ModuleDependencySorter.sort(
            items = pending,
            idOf = { it.description.id },
            dependenciesOf = { module -> module.description.dependencies.map { dep -> dep.id } }
        )
        return TopoSortResult(result.sorted, result.cyclic)
    }

    fun loadSingle(jarPath: Path): ModuleLoadResult {
        val fileName = jarPath.fileName.toString()
        log.info("Processing module jar: $fileName")

        val description: ModuleDescription = try {
            metadataReader.read(jarPath)
        } catch (e: MetadataException) {
            log.severe("Metadata error in $fileName: ${e.message}")
            return ModuleLoadResult.Failure(jarPath, e)
        } catch (e: Exception) {
            log.severe("Unexpected error reading metadata from $fileName: ${e.message}")
            return ModuleLoadResult.Failure(jarPath, e)
        }

        return loadResolved(jarPath, fileName, description)
    }

    private fun loadResolved(
        jarPath: Path,
        fileName: String,
        description: ModuleDescription
    ): ModuleLoadResult {
        if (registry.contains(description.id)) {
            val existing = registry.get(description.id)!!
            val error = DuplicateModuleException(
                moduleId = description.id,
                existingJar = existing.description.name,
                duplicateJar = fileName
            )
            log.severe(error.message)
            return ModuleLoadResult.Failure(jarPath, error, description.id)
        }

        val classLoader = createClassLoader(description, jarPath, fileName)
            ?: return ModuleLoadResult.Failure(
                jarPath,
                RuntimeException("Failed to create ModuleClassLoader for '${description.id}'"),
                description.id
            )

        val container = loadAndInstantiate(classLoader, description, jarPath, fileName)
            ?: return ModuleLoadResult.Failure(
                jarPath,
                RuntimeException("Failed to instantiate module '${description.id}'"),
                description.id
            )

        log.info("Successfully loaded module '${description.id}' from $fileName")
        return ModuleLoadResult.Success(jarPath, container)
    }

    private fun createClassLoader(
        description: ModuleDescription,
        jarPath: Path,
        fileName: String
    ): ModuleClassLoader? {
        val jarUrl = try {
            jarPath.toUri().toURL()
        } catch (e: Exception) {
            log.severe("Invalid jar URL for $fileName: ${e.message}")
            return null
        }

        val libraryUrls: List<URL> = if (description.libraries.isNotEmpty() && libraryResolver != null) {
            libraryResolver.resolve(description.libraries)
        } else {
            if (description.libraries.isNotEmpty()) {
                log.warning("Module '${description.id}' declares libraries but no LibraryResolver is configured")
            }
            emptyList()
        }

        val urls = (listOf(jarUrl) + libraryUrls).toTypedArray()

        val pluginClassLoaders = description.dependPlugins.mapNotNull { pluginName ->
            val loader = pluginClassLoaderResolver(pluginName)
            if (loader == null) {
                log.warning("Module '${description.id}' declares dependPlugins '$pluginName' but it is not loaded")
            }
            loader
        }

        // Wire the ClassLoaders of already-loaded module dependencies so this module
        // can resolve classes exported by the modules it depends on. Dependencies are
        // loaded first thanks to the topological ordering in loadAll().
        val dependencyLoaders = resolveDependencyClassLoaders(
            description.dependencies.map { it.id }
        ) { id -> registry.get(id)?.context as? ClassLoaderHolder }

        // Expose only the packages this module declares via @ModuleSpec(exports=...).
        // Combined with the dependency wiring above, this lets a dependent module load
        // these types across the module boundary and consume the services type-safely.
        val visibility = ModuleClassVisibility(
            moduleId = description.id,
            exportedPackages = description.exports.toSet(),
            importedModules = description.dependencies.map { it.id }.toSet()
        )

        return try {
            ModuleClassLoader(
                moduleId = description.id,
                urls = urls,
                parent = parentClassLoader,
                strategy = ClassLoaderStrategy.HYBRID,
                sharedFilter = SharedClassFilter.default(),
                visibility = visibility,
                dependencyClassLoaders = dependencyLoaders,
                pluginClassLoaders = pluginClassLoaders
            )
        } catch (e: Exception) {
            log.severe("Failed to create ClassLoader for module '${description.id}': ${e.message}")
            null
        }
    }

    private fun loadAndInstantiate(
        classLoader: ModuleClassLoader,
        description: ModuleDescription,
        jarPath: Path,
        fileName: String
    ): ModuleContainer? {
        val mainClass = try {
            instantiation.loadMainClass(classLoader, description)
        } catch (e: ModuleInstantiationException) {
            log.severe("Failed to load main class for module '${description.id}': ${e.message}")
            closeSafely(classLoader)
            return null
        }

        val instance = try {
            instantiation.createInstance(mainClass, description)
        } catch (e: ModuleInstantiationException) {
            log.severe("Failed to instantiate module '${description.id}': ${e.message}")
            closeSafely(classLoader)
            return null
        }

        val container = ModuleContainer(instance)

        val moduleDataFolder = modulesDataFolder.resolve(description.id)

        val context: ModuleContext = contextFactory.create(
            api = arcAPI,
            module = instance,
            description = description,
            dataFolder = moduleDataFolder,
            classLoader = classLoader,
            owner = container
        )

        try {
            instance.onLoad(context)
        } catch (e: Exception) {
            log.severe("Module '${description.id}' threw exception during onLoad(): ${e.message}")
            runCatching { context.cleanupScope.close() }
            closeSafely(classLoader)
            container.transitionToFailed(e)
            return null
        }

        container.transitionToLoad(context)
        registry.register(container)
        return container
    }

    private fun closeSafely(classLoader: ModuleClassLoader) {
        try {
            classLoader.close()
        } catch (e: Exception) {
            log.warning("Failed to close ModuleClassLoader: ${e.message}")
        }
    }

    private data class PendingModule(
        val jarPath: Path,
        val fileName: String,
        val description: ModuleDescription
    )

    private data class TopoSortResult(
        val sorted: List<PendingModule>,
        val cyclic: List<PendingModule>
    )
}

/**
 * Resolves the [ModuleClassLoader]s of a module's declared dependencies so the new
 * module can see classes they export. [holderLookup] maps a dependency id to the
 * already-loaded dependency's [ClassLoaderHolder] (typically its ModuleContext);
 * dependency ids that are not yet loaded, expose no [ClassLoaderHolder], or whose
 * ClassLoader is not a [ModuleClassLoader] are skipped. Order is preserved.
 */
internal fun resolveDependencyClassLoaders(
    dependencyIds: List<String>,
    holderLookup: (String) -> ClassLoaderHolder?
): List<ModuleClassLoader> = dependencyIds.mapNotNull { id ->
    holderLookup(id)?.provideClassLoader() as? ModuleClassLoader
}
