package kr.acda.arccore.loader.loader

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for [ModuleDependencySorter] — the topological ordering / cycle detection
 * that drives module load order (Bug 1).
 */
class ModuleDependencySorterTest {

    /** Sorts string ids; [graph] maps an id to the ids it depends on (must load after). */
    private fun sort(graph: Map<String, List<String>>): ModuleDependencySorter.Result<String> =
        ModuleDependencySorter.sort(
            items = graph.keys.toList(),
            idOf = { it },
            dependenciesOf = { graph[it] ?: emptyList() }
        )

    private fun assertBefore(result: ModuleDependencySorter.Result<String>, earlier: String, later: String) {
        val sorted = result.sorted
        assertTrue(
            sorted.indexOf(earlier) < sorted.indexOf(later),
            "expected '$earlier' before '$later' in $sorted"
        )
    }

    @Test
    fun `empty input yields empty result`() {
        val result = sort(emptyMap())
        assertTrue(result.sorted.isEmpty())
        assertTrue(result.cyclic.isEmpty())
    }

    @Test
    fun `single module with no dependencies is sorted`() {
        val result = sort(mapOf("a" to emptyList()))
        assertEquals(listOf("a"), result.sorted)
        assertTrue(result.cyclic.isEmpty())
    }

    @Test
    fun `dependency is ordered before the module that declares it`() {
        // a depends on b, b depends on c  => load order c, b, a
        val result = sort(mapOf("a" to listOf("b"), "b" to listOf("c"), "c" to emptyList()))
        assertEquals(listOf("c", "b", "a"), result.sorted)
        assertTrue(result.cyclic.isEmpty())
    }

    @Test
    fun `diamond dependencies load the shared dependency first and dependent last`() {
        // d -> b, d -> c, b -> a, c -> a
        val result = sort(
            mapOf(
                "d" to listOf("b", "c"),
                "b" to listOf("a"),
                "c" to listOf("a"),
                "a" to emptyList()
            )
        )
        assertTrue(result.cyclic.isEmpty())
        assertBefore(result, "a", "b")
        assertBefore(result, "a", "c")
        assertBefore(result, "b", "d")
        assertBefore(result, "c", "d")
        // deterministic tie-breaking by id
        assertEquals(listOf("a", "b", "c", "d"), result.sorted)
    }

    @Test
    fun `independent modules are all sorted in deterministic id order`() {
        val result = sort(mapOf("c" to emptyList(), "a" to emptyList(), "b" to emptyList()))
        assertEquals(listOf("a", "b", "c"), result.sorted)
        assertTrue(result.cyclic.isEmpty())
    }

    @Test
    fun `dependency on a module outside the batch is ignored`() {
        val result = sort(mapOf("a" to listOf("external-lib")))
        assertEquals(listOf("a"), result.sorted)
        assertTrue(result.cyclic.isEmpty())
    }

    @Test
    fun `self dependency does not create a cycle`() {
        val result = sort(mapOf("a" to listOf("a")))
        assertEquals(listOf("a"), result.sorted)
        assertTrue(result.cyclic.isEmpty())
    }

    @Test
    fun `two-module cycle is reported as cyclic and not sorted`() {
        val result = sort(mapOf("a" to listOf("b"), "b" to listOf("a")))
        assertTrue(result.sorted.isEmpty())
        assertEquals(setOf("a", "b"), result.cyclic.toSet())
    }

    @Test
    fun `three-module cycle is reported as cyclic`() {
        val result = sort(mapOf("a" to listOf("b"), "b" to listOf("c"), "c" to listOf("a")))
        assertTrue(result.sorted.isEmpty())
        assertEquals(setOf("a", "b", "c"), result.cyclic.toSet())
    }

    @Test
    fun `module depending on a cycle is also treated as cyclic`() {
        // a <-> b cycle; c depends on a, so c can never reach in-degree zero
        val result = sort(
            mapOf("a" to listOf("b"), "b" to listOf("a"), "c" to listOf("a"))
        )
        assertTrue(result.sorted.isEmpty())
        assertEquals(setOf("a", "b", "c"), result.cyclic.toSet())
    }

    @Test
    fun `acyclic modules are sorted while cyclic ones are separated`() {
        // x independent; a <-> b cycle
        val result = sort(
            mapOf("x" to emptyList(), "a" to listOf("b"), "b" to listOf("a"))
        )
        assertEquals(listOf("x"), result.sorted)
        assertEquals(setOf("a", "b"), result.cyclic.toSet())
    }

    @Test
    fun `every input item appears exactly once across sorted and cyclic`() {
        val graph = mapOf(
            "a" to listOf("b"),
            "b" to emptyList(),
            "c" to listOf("d"),
            "d" to listOf("c"), // c, d cycle
            "e" to emptyList()
        )
        val result = sort(graph)
        assertEquals(graph.keys, (result.sorted + result.cyclic).toSet())
        assertEquals(graph.size, result.sorted.size + result.cyclic.size)
    }

    @Test
    fun `input order does not affect deterministic output`() {
        val graph = mapOf("d" to listOf("a"), "a" to emptyList(), "c" to emptyList(), "b" to listOf("a"))
        val forward = ModuleDependencySorter.sort(graph.keys.toList(), { it }, { graph[it] ?: emptyList() })
        val reversed = ModuleDependencySorter.sort(graph.keys.toList().reversed(), { it }, { graph[it] ?: emptyList() })
        assertEquals(forward.sorted, reversed.sorted)
    }

    @Test
    fun `items sharing an id are grouped and preserved in the output`() {
        // Two distinct items share id "a"; "b" depends on "a".
        data class M(val tag: String, val id: String, val deps: List<String>)
        val items = listOf(
            M("a1", "a", emptyList()),
            M("a2", "a", emptyList()),
            M("b", "b", listOf("a"))
        )
        val result = ModuleDependencySorter.sort(items, idOf = { it.id }, dependenciesOf = { it.deps })

        assertTrue(result.cyclic.isEmpty())
        assertEquals(3, result.sorted.size)
        // both "a" items precede the "b" item
        assertEquals(2, result.sorted.indexOfFirst { it.id == "b" })
    }
}
