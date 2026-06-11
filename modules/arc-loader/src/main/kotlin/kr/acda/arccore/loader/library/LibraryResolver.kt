package kr.acda.arccore.loader.library

import org.apache.maven.repository.internal.MavenRepositorySystemUtils
import org.eclipse.aether.DefaultRepositorySystemSession
import org.eclipse.aether.RepositorySystem
import org.eclipse.aether.artifact.DefaultArtifact
import org.eclipse.aether.collection.CollectRequest
import org.eclipse.aether.connector.basic.BasicRepositoryConnectorFactory
import org.eclipse.aether.graph.Dependency
import org.eclipse.aether.impl.DefaultServiceLocator
import org.eclipse.aether.repository.LocalRepository
import org.eclipse.aether.repository.RemoteRepository
import org.eclipse.aether.resolution.DependencyRequest
import org.eclipse.aether.resolution.DependencyResolutionException
import org.eclipse.aether.spi.connector.RepositoryConnectorFactory
import org.eclipse.aether.spi.connector.transport.TransporterFactory
import org.eclipse.aether.transport.http.HttpTransporterFactory
import org.eclipse.aether.util.artifact.JavaScopes
import org.eclipse.aether.util.filter.DependencyFilterUtils
import java.io.File
import java.net.URL
import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.Logger

/**
 * Resolves a module's declared Maven library coordinates — including their transitive
 * dependencies — using Eclipse Aether (Maven Resolver).
 *
 * Artifacts are downloaded into [cacheDir] (a local Maven repository layout, typically
 * plugins/ARCCore/libraries/) from Maven Central, and the resolved JAR files are returned
 * as URLs for the module's ClassLoader.
 *
 * Failures (malformed coordinates, download errors, unreachable repository) are logged as
 * warnings and skipped; resolution of the remaining coordinates — and module loading itself —
 * continues so a single bad library never brings the server down.
 */
class LibraryResolver(private val cacheDir: Path) {

    private val log = Logger.getLogger(LibraryResolver::class.java.name)

    private val central: RemoteRepository =
        RemoteRepository.Builder("central", "default", "https://repo1.maven.org/maven2/").build()

    // RepositorySystem is heavyweight to construct; build it once lazily and reuse it.
    private val repositorySystem: RepositorySystem by lazy { newRepositorySystem() }

    fun resolve(coordinates: List<String>): List<URL> {
        if (coordinates.isEmpty()) return emptyList()
        Files.createDirectories(cacheDir)

        val system = repositorySystem
        val session = newSession(system)

        // Preserve insertion order while de-duplicating shared transitive deps by file path.
        val resolved = LinkedHashMap<String, URL>()
        for (coordinate in coordinates) {
            try {
                for (file in resolveTransitively(system, session, coordinate)) {
                    resolved[file.absolutePath] = file.toURI().toURL()
                }
            } catch (e: Exception) {
                log.warning("Failed to resolve library '$coordinate': ${e.message}")
            }
        }
        return resolved.values.toList()
    }

    private fun resolveTransitively(
        system: RepositorySystem,
        session: DefaultRepositorySystemSession,
        coordinate: String
    ): List<File> {
        // Throws IllegalArgumentException on a malformed coordinate — caught by the caller.
        val artifact = DefaultArtifact(coordinate)

        val collectRequest = CollectRequest().apply {
            root = Dependency(artifact, JavaScopes.COMPILE)
            addRepository(central)
        }

        // Runtime classpath = compile + runtime scopes; excludes provided, system and test.
        // Version conflicts fall back to Aether's default nearest-wins ConflictResolver.
        val filter = DependencyFilterUtils.classpathFilter(JavaScopes.RUNTIME)
        val dependencyRequest = DependencyRequest(collectRequest, filter)

        return try {
            val results = system.resolveDependencies(session, dependencyRequest).artifactResults
            results.mapNotNull { it.artifact?.file }
        } catch (e: DependencyResolutionException) {
            // Salvage whatever resolved so a single missing transitive dep doesn't drop the rest.
            log.warning("Partial resolution failure for library '$coordinate': ${e.message}")
            e.result?.artifactResults
                ?.mapNotNull { it.artifact?.file }
                ?: emptyList()
        }
    }

    private fun newRepositorySystem(): RepositorySystem {
        val locator = MavenRepositorySystemUtils.newServiceLocator()
        locator.addService(RepositoryConnectorFactory::class.java, BasicRepositoryConnectorFactory::class.java)
        locator.addService(TransporterFactory::class.java, HttpTransporterFactory::class.java)
        locator.setErrorHandler(object : DefaultServiceLocator.ErrorHandler() {
            override fun serviceCreationFailed(type: Class<*>, impl: Class<*>, exception: Throwable) {
                log.warning("Aether service creation failed for ${type.name}: ${exception.message}")
            }
        })
        return locator.getService(RepositorySystem::class.java)
    }

    private fun newSession(system: RepositorySystem): DefaultRepositorySystemSession {
        val session = MavenRepositorySystemUtils.newSession()
        val localRepo = LocalRepository(cacheDir.toFile())
        session.localRepositoryManager = system.newLocalRepositoryManager(session, localRepo)
        return session
    }
}
