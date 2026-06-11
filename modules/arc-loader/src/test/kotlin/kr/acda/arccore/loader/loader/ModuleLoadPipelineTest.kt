package kr.acda.arccore.loader.loader

import kr.acda.arccore.api.ArcAPI
import kr.acda.arccore.api.module.ModuleDependency
import kr.acda.arccore.api.module.ModuleDescription
import kr.acda.arccore.api.module.description.version.ModuleVersion
import kr.acda.arccore.loader.loader.exception.CircularDependencyException
import kr.acda.arccore.loader.loader.exception.DuplicateModuleException
import kr.acda.arccore.loader.metadata.ModuleMetadataReader
import kr.acda.arccore.loader.metadata.exception.MetadataException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger

/**
 * Integration tests for [ModuleLoadPipeline.loadAll] covering the dependency-ordered
 * load flow (Bug 1): metadata is read up front, cycles are failed with
 * [CircularDependencyException], and a per-jar failure never aborts the batch.
 *
 * Modules are backed by empty placeholder jars plus a fake [ModuleMetadataReader], so
 * every module that survives ordering fails later at instantiation — that is expected;
 * these tests assert ordering / failure-classification behavior, not successful loads.
 */
class ModuleLoadPipelineTest {

    @TempDir
    lateinit var modulesDir: Path

    private fun desc(
        id: String,
        deps: List<String> = emptyList(),
        version: ModuleVersion = ModuleVersion(1, 0, 0)
    ): ModuleDescription =
        ModuleDescription.EMPTY.copy(
            id = id,
            name = id,
            version = version,
            dependencies = deps.map { ModuleDependency(id = it) }
        )

    /** Maps a jar file name to a description, or marks the file as a metadata failure. */
    private class FakeReader(
        private val byFileName: Map<String, ModuleDescription>,
        private val failingFiles: Set<String> = emptySet()
    ) : ModuleMetadataReader {
        override fun read(jarPath: Path): ModuleDescription {
            val name = jarPath.fileName.toString()
            if (name in failingFiles) throw MetadataException("simulated metadata failure: $name")
            return byFileName[name] ?: throw MetadataException("no metadata for $name")
        }

        override fun read(inputStream: InputStream): ModuleDescription =
            throw UnsupportedOperationException("not used in tests")
    }

    /** Never invoked on the placeholder-jar path (instantiation fails before the API is used). */
    private val stubApi: ArcAPI = object : ArcAPI {
        override val plugin get() = throw NotImplementedError()
        override val registry get() = throw NotImplementedError()
        override val moduleManager get() = throw NotImplementedError()
        override val commandManager get() = throw NotImplementedError()
        override val eventManager get() = throw NotImplementedError()
        override val container get() = throw NotImplementedError()
        override val serviceRegistry get() = throw NotImplementedError()
        override val commandRegistry get() = throw NotImplementedError()
    }

    private fun touchJar(name: String) {
        Files.createFile(modulesDir.resolve(name))
    }

    private fun pipeline(reader: ModuleMetadataReader): ModuleLoadPipeline =
        ModuleLoadPipeline(
            arcAPI = stubApi,
            metadataReader = reader,
            parentClassLoader = javaClass.classLoader,
            modulesDataFolder = modulesDir,
            registry = DefaultModuleRegistry()
        )

    @Test
    fun `circular dependency modules fail with CircularDependencyException`() {
        touchJar("a.jar")
        touchJar("b.jar")
        val reader = FakeReader(
            mapOf(
                "a.jar" to desc("a", deps = listOf("b")),
                "b.jar" to desc("b", deps = listOf("a"))
            )
        )

        val results = pipeline(reader).loadAll(modulesDir)

        assertEquals(2, results.size)
        val cyclicFailures = results.filterIsInstance<ModuleLoadResult.Failure>()
            .filter { it.error is CircularDependencyException }
        assertEquals(2, cyclicFailures.size)
        // the exception lists both members of the cycle (sorted)
        val ex = cyclicFailures.first().error as CircularDependencyException
        assertEquals(listOf("a", "b"), ex.moduleIds)
    }

    @Test
    fun `acyclic modules are not failed as circular`() {
        touchJar("a.jar")
        touchJar("b.jar")
        val reader = FakeReader(
            mapOf(
                "a.jar" to desc("a"),
                "b.jar" to desc("b", deps = listOf("a"))
            )
        )

        val results = pipeline(reader).loadAll(modulesDir)

        assertEquals(2, results.size)
        assertTrue(
            results.filterIsInstance<ModuleLoadResult.Failure>().none { it.error is CircularDependencyException },
            "acyclic modules must not be reported as circular dependencies"
        )
    }

    @Test
    fun `metadata failure produces a failure but does not stop other modules`() {
        touchJar("good.jar")
        touchJar("bad.jar")
        val reader = FakeReader(
            byFileName = mapOf("good.jar" to desc("good")),
            failingFiles = setOf("bad.jar")
        )

        val results = pipeline(reader).loadAll(modulesDir)

        assertEquals(2, results.size)
        val bad = results.first { it.jarPath.fileName.toString() == "bad.jar" }
        assertTrue(bad is ModuleLoadResult.Failure)
        assertTrue((bad as ModuleLoadResult.Failure).error is MetadataException)
    }

    @Test
    fun `empty directory yields no results`() {
        val results = pipeline(FakeReader(emptyMap())).loadAll(modulesDir)
        assertTrue(results.isEmpty())
    }

    @Test
    fun `result count equals the number of discovered jars`() {
        touchJar("a.jar")
        touchJar("b.jar")
        touchJar("c.jar")
        val reader = FakeReader(
            mapOf(
                "a.jar" to desc("a"),
                "b.jar" to desc("b", deps = listOf("a")),
                "c.jar" to desc("c", deps = listOf("x")) // x absent -> external dependency, ignored
            )
        )

        val results = pipeline(reader).loadAll(modulesDir)

        assertEquals(3, results.size)
    }

    @Test
    fun `second jar declaring an already-claimed id fails as a duplicate`() {
        touchJar("alpha.jar")
        touchJar("beta.jar")
        val reader = FakeReader(
            mapOf(
                "alpha.jar" to desc("dup"),
                "beta.jar" to desc("dup")
            )
        )

        val results = pipeline(reader).loadAll(modulesDir)

        assertEquals(2, results.size)
        val duplicates = results.filterIsInstance<ModuleLoadResult.Failure>()
            .filter { it.error is DuplicateModuleException }
        assertEquals(1, duplicates.size)
        // the alphabetically-first jar keeps the id; beta.jar is the rejected duplicate
        val dupFailure = duplicates.single()
        assertEquals("beta.jar", dupFailure.jarPath.fileName.toString())
        assertEquals("dup", (dupFailure.error as DuplicateModuleException).moduleId)
    }

    @Test
    fun `duplicate detection does not depend on the winner loading successfully`() {
        // The winning placeholder jar cannot instantiate, yet the later jar is still
        // rejected as a duplicate rather than retried as a fresh load.
        touchJar("alpha.jar")
        touchJar("beta.jar")
        val reader = FakeReader(mapOf("alpha.jar" to desc("dup"), "beta.jar" to desc("dup")))

        val results = pipeline(reader).loadAll(modulesDir)

        val beta = results.first { it.jarPath.fileName.toString() == "beta.jar" }
        assertTrue(beta is ModuleLoadResult.Failure)
        assertTrue((beta as ModuleLoadResult.Failure).error is DuplicateModuleException)
    }

    @Test
    fun `three jars sharing an id reject all but the first`() {
        touchJar("a.jar")
        touchJar("b.jar")
        touchJar("c.jar")
        val reader = FakeReader(
            mapOf("a.jar" to desc("same"), "b.jar" to desc("same"), "c.jar" to desc("same"))
        )

        val results = pipeline(reader).loadAll(modulesDir)

        assertEquals(3, results.size)
        val rejected = results.filterIsInstance<ModuleLoadResult.Failure>()
            .filter { it.error is DuplicateModuleException }
            .map { it.jarPath.fileName.toString() }
            .toSet()
        assertEquals(setOf("b.jar", "c.jar"), rejected)
    }

    @Test
    fun `a duplicate id does not prevent other modules from being processed`() {
        touchJar("dup1.jar")
        touchJar("dup2.jar")
        touchJar("other.jar")
        val reader = FakeReader(
            mapOf(
                "dup1.jar" to desc("dup"),
                "dup2.jar" to desc("dup"),
                "other.jar" to desc("other")
            )
        )

        val results = pipeline(reader).loadAll(modulesDir)

        assertEquals(3, results.size)
        val duplicates = results.filterIsInstance<ModuleLoadResult.Failure>()
            .filter { it.error is DuplicateModuleException }
        assertEquals(1, duplicates.size)
        assertEquals("dup2.jar", duplicates.single().jarPath.fileName.toString())
        // 'other' must not be flagged as a duplicate
        assertTrue(
            results.filterIsInstance<ModuleLoadResult.Failure>()
                .none { it.error is DuplicateModuleException && it.moduleId == "other" }
        )
    }

    @Test
    fun `highest version wins regardless of filename order`() {
        // 'alpha.jar' sorts first but declares the lower version; the higher-version
        // 'beta.jar' must win and 'alpha.jar' must be rejected as the duplicate.
        touchJar("alpha.jar")
        touchJar("beta.jar")
        val reader = FakeReader(
            mapOf(
                "alpha.jar" to desc("dup", version = ModuleVersion(1, 0, 0)),
                "beta.jar" to desc("dup", version = ModuleVersion(2, 0, 0))
            )
        )

        val results = pipeline(reader).loadAll(modulesDir)

        assertEquals(2, results.size)
        val duplicates = results.filterIsInstance<ModuleLoadResult.Failure>()
            .filter { it.error is DuplicateModuleException }
        assertEquals(1, duplicates.size)
        assertEquals("alpha.jar", duplicates.single().jarPath.fileName.toString())
    }

    @Test
    fun `equal versions fall back to filename order`() {
        touchJar("alpha.jar")
        touchJar("beta.jar")
        val reader = FakeReader(
            mapOf(
                "alpha.jar" to desc("dup", version = ModuleVersion(1, 2, 3)),
                "beta.jar" to desc("dup", version = ModuleVersion(1, 2, 3))
            )
        )

        val results = pipeline(reader).loadAll(modulesDir)

        val duplicates = results.filterIsInstance<ModuleLoadResult.Failure>()
            .filter { it.error is DuplicateModuleException }
        assertEquals(1, duplicates.size)
        assertEquals("beta.jar", duplicates.single().jarPath.fileName.toString())
    }

    @Test
    fun `duplicate ids are reported with a warning log`() {
        touchJar("alpha.jar")
        touchJar("beta.jar")
        val reader = FakeReader(mapOf("alpha.jar" to desc("dup"), "beta.jar" to desc("dup")))

        val logger = Logger.getLogger(ModuleLoadPipeline::class.java.name)
        val captured = mutableListOf<LogRecord>()
        val handler = object : Handler() {
            override fun publish(record: LogRecord) { captured.add(record) }
            override fun flush() {}
            override fun close() {}
        }
        logger.addHandler(handler)
        try {
            pipeline(reader).loadAll(modulesDir)
        } finally {
            logger.removeHandler(handler)
        }

        assertTrue(
            captured.any { it.level == Level.WARNING && it.message?.contains("Duplicate module id 'dup'") == true },
            "expected a WARNING log mentioning the duplicate id"
        )
    }
}
