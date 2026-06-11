package kr.acda.arccore.runtime.dependency

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class DependencyGraphTest {

    @Test
    fun `build with no containers creates empty graph`() {
        val graph = DependencyGraph.build(emptyList())
        assertTrue(graph.nodes.isEmpty())
        assertTrue(graph.edges.isEmpty())
        assertTrue(graph.reverseEdges.isEmpty())
    }

    @Test
    fun `build correctly assigns nodes`() {
        val a = mockContainer("a")
        val b = mockContainer("b")
        val graph = DependencyGraph.build(listOf(a, b))

        assertEquals(setOf("a", "b"), graph.nodes.keys)
        assertSame(a, graph.nodes["a"])
        assertSame(b, graph.nodes["b"])
    }

    @Test
    fun `build creates edges for hard dependencies in graph`() {
        val b = mockContainer("b")
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))
        val graph = DependencyGraph.build(listOf(a, b))

        assertTrue("b" in graph.edges["a"]!!)
    }

    @Test
    fun `build creates edges for soft dependencies in graph`() {
        val b = mockContainer("b")
        val a = mockContainer("a", softDeps = listOf(softDep("b")))
        val graph = DependencyGraph.build(listOf(a, b))

        assertTrue("b" in graph.edges["a"]!!)
    }

    @Test
    fun `build ignores dependencies not in graph`() {
        val a = mockContainer("a", hardDeps = listOf(hardDep("external")))
        val graph = DependencyGraph.build(listOf(a))

        assertTrue(graph.edges["a"]!!.isEmpty())
    }

    @Test
    fun `build creates correct reverse edges`() {
        val b = mockContainer("b")
        val a = mockContainer("a", hardDeps = listOf(hardDep("b")))
        val graph = DependencyGraph.build(listOf(a, b))

        assertTrue("a" in graph.reverseEdges["b"]!!)
        assertTrue(graph.reverseEdges["a"]!!.isEmpty())
    }

    @Test
    fun `dependenciesOf returns empty set for unknown module`() {
        val graph = DependencyGraph.build(emptyList())
        assertTrue(graph.dependenciesOf("nonexistent").isEmpty())
    }

    @Test
    fun `declaredDependenciesOf returns all deps`() {
        val hard = hardDep("b")
        val soft = softDep("c")
        val a = mockContainer("a", hardDeps = listOf(hard), softDeps = listOf(soft))
        val graph = DependencyGraph.build(listOf(a))

        val declared = graph.declaredDependenciesOf("a")
        assertTrue(declared.contains(hard))
        assertTrue(declared.contains(soft))
        assertEquals(2, declared.size)
    }

    @Test
    fun `buildSubgraph filters correctly`() {
        val a = mockContainer("a")
        val b = mockContainer("b")
        val c = mockContainer("c")
        val graph = DependencyGraph.buildSubgraph(listOf(a, b, c), setOf("a", "b"))

        assertEquals(setOf("a", "b"), graph.nodes.keys)
        assertFalse("c" in graph.nodes)
    }
}
