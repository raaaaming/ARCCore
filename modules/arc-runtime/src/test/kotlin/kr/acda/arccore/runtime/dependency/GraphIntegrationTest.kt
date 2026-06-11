package kr.acda.arccore.runtime.dependency

import kr.acda.arccore.runtime.lifecycle.LifecycleOrchestrator
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class GraphIntegrationTest {

    private val orchestrator = LifecycleOrchestrator()
    private val integration = GraphIntegration(orchestrator = orchestrator)

    @Test
    fun `validateOnly returns Valid for clean graph`() {
        val b = mockContainer("b")
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))

        val result = integration.validateOnly(listOf(a, b))
        assertTrue(result.isValid)
    }

    @Test
    fun `validateOnly returns Invalid for cycle`() {
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))
        val b = mockContainer("b", hardDeps = listOf(hardDep("a")))

        val result = integration.validateOnly(listOf(a, b))
        assertTrue(result.isInvalid)
        val invalid = result as GraphValidationResult.Invalid
        assertTrue(invalid.hasCycles)
    }

    @Test
    fun `validateAndSort throws GraphValidationException on error`() {
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))
        val b = mockContainer("b", hardDeps = listOf(hardDep("a")))

        val ex = assertThrows(GraphValidationException::class.java) {
            integration.validateAndSort(listOf(a, b))
        }
        assertTrue(ex.violations.isNotEmpty())
        assertTrue(ex.violations.any { it is DependencyViolation.CircularDependency })
    }

    @Test
    fun `validateAndSort returns sorted on valid graph`() {
        val b = mockContainer("b")
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))

        val sorted = integration.validateAndSort(listOf(a, b))
        val ids = sorted.map { it.module.id }
        assertTrue(ids.indexOf("b") < ids.indexOf("a")) { "Expected b before a, got: $ids" }
    }

    @Test
    fun `sortForDisable returns reversed order`() {
        val b = mockContainer("b")
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))

        val enableOrder = integration.validateAndSort(listOf(a, b)).map { it.module.id }
        val disableOrder = integration.sortForDisable(listOf(a, b)).map { it.module.id }
        assertEquals(enableOrder.reversed(), disableOrder)
    }

    @Test
    fun `sortForDisable falls back to orchestrator on invalid graph`() {
        val a = mockContainer("a", hardDeps = listOf(hardDep("missing")))

        val result = integration.sortForDisable(listOf(a))
        assertEquals(1, result.size)
        assertEquals("a", result[0].module.id)
    }
}
