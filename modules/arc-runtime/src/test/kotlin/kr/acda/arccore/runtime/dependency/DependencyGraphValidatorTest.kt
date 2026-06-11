package kr.acda.arccore.runtime.dependency

import kr.acda.arccore.api.module.description.version.ModuleVersion
import kr.acda.arccore.api.module.description.version.VersionRange
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class DependencyGraphValidatorTest {

    private val validator = DependencyGraphValidator()

    // ── checkMissingDependencies ──────────────────────────────────

    @Test
    fun `missing hard dep detected`() {
        val a = mockContainer("a", hardDeps = listOf(hardDep("missing")))
        val graph = DependencyGraph.build(listOf(a))

        val violations = validator.checkMissingDependencies(graph)
        assertEquals(1, violations.size)
        assertEquals("a", violations[0].dependentId)
        assertEquals("missing", violations[0].missingId)
    }

    @Test
    fun `present hard dep not flagged`() {
        val b = mockContainer("b")
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))
        val graph = DependencyGraph.build(listOf(a, b))

        assertTrue(validator.checkMissingDependencies(graph).isEmpty())
    }

    @Test
    fun `optional dep not flagged when missing`() {
        val a = mockContainer("a", softDeps = listOf(softDep("missing")))
        val graph = DependencyGraph.build(listOf(a))

        assertTrue(validator.checkMissingDependencies(graph).isEmpty())
    }

    // ── checkVersionMismatches ────────────────────────────────────

    @Test
    fun `version mismatch for hard dep detected`() {
        val b = mockContainer("b", version = ModuleVersion(1, 0, 0))
        val range = VersionRange.Minimum(ModuleVersion(2, 0, 0))
        val a = mockContainer("a", hardDeps = listOf(hardDep("b", range)))
        val graph = DependencyGraph.build(listOf(a, b))

        val violations = validator.checkVersionMismatches(graph)
        assertEquals(1, violations.size)
        assertEquals("a", violations[0].dependentId)
        assertEquals("b", violations[0].dependencyId)
        assertEquals(range, violations[0].required)
        assertEquals(ModuleVersion(1, 0, 0), violations[0].actual)
    }

    @Test
    fun `version satisfied not flagged`() {
        val b = mockContainer("b", version = ModuleVersion(2, 0, 0))
        val range = VersionRange.Minimum(ModuleVersion(1, 0, 0))
        val a = mockContainer("a", hardDeps = listOf(hardDep("b", range)))
        val graph = DependencyGraph.build(listOf(a, b))

        assertTrue(validator.checkVersionMismatches(graph).isEmpty())
    }

    @Test
    fun `no version range specified no error`() {
        val b = mockContainer("b", version = ModuleVersion(1, 0, 0))
        val a = mockContainer("a", hardDeps = listOf(hardDep("b", null)))
        val graph = DependencyGraph.build(listOf(a, b))

        assertTrue(validator.checkVersionMismatches(graph).isEmpty())
    }

    @Test
    fun `soft dep version mismatch detected`() {
        val b = mockContainer("b", version = ModuleVersion(1, 0, 0))
        val range = VersionRange.Exact(ModuleVersion(2, 0, 0))
        val a = mockContainer("a", softDeps = listOf(softDep("b", range)))
        val graph = DependencyGraph.build(listOf(a, b))

        val violations = validator.checkVersionMismatches(graph)
        assertEquals(1, violations.size)
        assertEquals("a", violations[0].dependentId)
        assertEquals("b", violations[0].dependencyId)
    }

    // ── checkMissingSoftDependencies ──────────────────────────────

    @Test
    fun `missing soft dep reports warning`() {
        val a = mockContainer("a", softDeps = listOf(softDep("optional_missing")))
        val graph = DependencyGraph.build(listOf(a))

        val violations = validator.checkMissingSoftDependencies(graph)
        assertEquals(1, violations.size)
        assertEquals("a", violations[0].dependentId)
        assertEquals("optional_missing", violations[0].missingId)
        assertEquals(DependencyViolation.Severity.WARNING, violations[0].severity)
    }

    @Test
    fun `present soft dep not flagged`() {
        val b = mockContainer("b")
        val a = mockContainer("a", softDeps = listOf(softDep("b")))
        val graph = DependencyGraph.build(listOf(a, b))

        assertTrue(validator.checkMissingSoftDependencies(graph).isEmpty())
    }

    // ── detectCycles ──────────────────────────────────────────────

    @Test
    fun `no cycle returns empty`() {
        val b = mockContainer("b")
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))
        val graph = DependencyGraph.build(listOf(a, b))

        assertTrue(validator.detectCycles(graph).isEmpty())
    }

    @Test
    fun `simple two-node cycle detected`() {
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))
        val b = mockContainer("b", hardDeps = listOf(hardDep("a")))
        val graph = DependencyGraph.build(listOf(a, b))

        val cycles = validator.detectCycles(graph)
        assertEquals(1, cycles.size)
        val cycle = cycles[0].cycle
        assertTrue(cycle.contains("a") && cycle.contains("b"))
    }

    @Test
    fun `three-node cycle detected`() {
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))
        val b = mockContainer("b", hardDeps = listOf(hardDep("c")))
        val c = mockContainer("c", hardDeps = listOf(hardDep("a")))
        val graph = DependencyGraph.build(listOf(a, b, c))

        val cycles = validator.detectCycles(graph)
        assertEquals(1, cycles.size)
        val cycle = cycles[0].cycle
        assertTrue(cycle.containsAll(listOf("a", "b", "c")))
    }

    @Test
    fun `duplicate cycle not reported twice`() {
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))
        val b = mockContainer("b", hardDeps = listOf(hardDep("a")))
        val graph = DependencyGraph.build(listOf(a, b))

        val cycles = validator.detectCycles(graph)
        assertEquals(1, cycles.size)
    }

    @Test
    fun `diamond dependency no cycle`() {
        val d = mockContainer("d")
        val b = mockContainer("b", hardDeps = listOf(hardDep("d")))
        val c = mockContainer("c", hardDeps = listOf(hardDep("d")))
        val a = mockContainer("a", hardDeps = listOf(hardDep("b"), hardDep("c")))
        val graph = DependencyGraph.build(listOf(a, b, c, d))

        assertTrue(validator.detectCycles(graph).isEmpty())
    }

    // ── topologicalSort ───────────────────────────────────────────

    @Test
    fun `single node sorted correctly`() {
        val a = mockContainer("a")
        val graph = DependencyGraph.build(listOf(a))

        val sorted = validator.topologicalSort(graph)
        assertEquals(listOf("a"), sorted.map { it.module.id })
    }

    @Test
    fun `linear chain A depends on B - B before A`() {
        val b = mockContainer("b")
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))
        val graph = DependencyGraph.build(listOf(a, b))

        val sorted = validator.topologicalSort(graph)
        val ids = sorted.map { it.module.id }
        assertTrue(ids.indexOf("b") < ids.indexOf("a")) { "Expected b before a, got: $ids" }
    }

    @Test
    fun `diamond dependency sorted correctly`() {
        val d = mockContainer("d")
        val b = mockContainer("b", hardDeps = listOf(hardDep("d")))
        val c = mockContainer("c", hardDeps = listOf(hardDep("d")))
        val a = mockContainer("a", hardDeps = listOf(hardDep("b"), hardDep("c")))
        val graph = DependencyGraph.build(listOf(a, b, c, d))

        val sorted = validator.topologicalSort(graph)
        val ids = sorted.map { it.module.id }
        val indexA = ids.indexOf("a")
        assertTrue(ids.indexOf("d") < ids.indexOf("b")) { "d before b: $ids" }
        assertTrue(ids.indexOf("d") < ids.indexOf("c")) { "d before c: $ids" }
        assertTrue(ids.indexOf("b") < indexA) { "b before a: $ids" }
        assertTrue(ids.indexOf("c") < indexA) { "c before a: $ids" }
    }

    // ── validate (통합) ───────────────────────────────────────────

    @Test
    fun `valid graph returns Valid with sorted order`() {
        val b = mockContainer("b")
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))

        val result = validator.validate(listOf(a, b))
        assertTrue(result.isValid)
        assertTrue(result is GraphValidationResult.Valid)
        val valid = result as GraphValidationResult.Valid
        val ids = valid.sortedForEnable.map { it.module.id }
        assertTrue(ids.indexOf("b") < ids.indexOf("a"))
    }

    @Test
    fun `cycle returns Invalid with hasCycles=true`() {
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))
        val b = mockContainer("b", hardDeps = listOf(hardDep("a")))

        val result = validator.validate(listOf(a, b))
        assertTrue(result.isInvalid)
        val invalid = result as GraphValidationResult.Invalid
        assertTrue(invalid.hasCycles)
        assertEquals(1, invalid.cycleViolations().size)
    }

    @Test
    fun `missing dep returns Invalid with hasMissingDependencies=true`() {
        val a = mockContainer("a", hardDeps = listOf(hardDep("nonexistent")))

        val result = validator.validate(listOf(a))
        assertTrue(result.isInvalid)
        val invalid = result as GraphValidationResult.Invalid
        assertTrue(invalid.hasMissingDependencies)
        assertEquals(1, invalid.missingViolations().size)
    }

    @Test
    fun `version mismatch returns Invalid`() {
        val b = mockContainer("b", version = ModuleVersion(1, 0, 0))
        val range = VersionRange.Minimum(ModuleVersion(2, 0, 0))
        val a = mockContainer("a", hardDeps = listOf(hardDep("b", range)))

        val result = validator.validate(listOf(a, b))
        assertTrue(result.isInvalid)
        val invalid = result as GraphValidationResult.Invalid
        assertTrue(invalid.hasVersionMismatches)
        assertEquals(1, invalid.versionViolations().size)
    }

    @Test
    fun `soft dep warning does not cause Invalid`() {
        val a = mockContainer("a", softDeps = listOf(softDep("missing_optional")))

        val result = validator.validate(listOf(a))
        assertTrue(result.isValid) {
            "soft dep missing should be WARNING only, not cause Invalid. result=$result"
        }
    }

    @Test
    fun `multiple violations collected`() {
        val a = mockContainer("a", hardDeps = listOf(hardDep("missing1"), hardDep("missing2")))

        val result = validator.validate(listOf(a))
        assertTrue(result.isInvalid)
        val invalid = result as GraphValidationResult.Invalid
        assertEquals(2, invalid.missingViolations().size)
    }
}
