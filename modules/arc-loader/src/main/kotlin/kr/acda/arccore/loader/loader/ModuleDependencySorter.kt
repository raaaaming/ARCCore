package kr.acda.arccore.loader.loader

import java.util.LinkedList

/**
 * Pure, side-effect-free topological sort used by [ModuleLoadPipeline] to decide the
 * order in which modules are loaded.
 *
 * Uses Kahn's algorithm over hard dependencies: a dependency is ordered before the
 * module that declares it. Dependencies whose id is not among the supplied items
 * (external modules) and self-dependencies are ignored. Items that take part in — or
 * transitively depend on — a cycle cannot be ordered and are returned in
 * [Result.cyclic]. Ties are broken by id so the output is deterministic regardless of
 * input order. Items sharing an id are grouped and kept together in the output.
 */
internal object ModuleDependencySorter {

    data class Result<T>(
        val sorted: List<T>,
        val cyclic: List<T>
    )

    fun <T> sort(
        items: List<T>,
        idOf: (T) -> String,
        dependenciesOf: (T) -> List<String>
    ): Result<T> {
        val byId: Map<String, List<T>> = items.groupBy(idOf)
        val ids: Set<String> = byId.keys

        val inDegree = HashMap<String, Int>()
        val adjacency = HashMap<String, MutableList<String>>()
        ids.forEach { id ->
            inDegree[id] = 0
            adjacency[id] = mutableListOf()
        }

        ids.forEach { id ->
            dependenciesOf(byId.getValue(id).first())
                .filter { it in ids && it != id }
                .distinct()
                .forEach { depId ->
                    // depId must load before id
                    adjacency.getValue(depId).add(id)
                    inDegree[id] = (inDegree[id] ?: 0) + 1
                }
        }

        val queue = LinkedList<String>()
        inDegree.filter { it.value == 0 }.keys.sorted().forEach { queue.add(it) }

        val sortedIds = mutableListOf<String>()
        while (queue.isNotEmpty()) {
            val id = queue.poll()
            sortedIds.add(id)
            adjacency.getValue(id).sorted().forEach { neighbor ->
                val remaining = (inDegree[neighbor] ?: 1) - 1
                inDegree[neighbor] = remaining
                if (remaining == 0) queue.add(neighbor)
            }
        }

        val sortedIdSet = sortedIds.toSet()
        val sorted = sortedIds.flatMap { byId.getValue(it) }
        val cyclic = ids.filter { it !in sortedIdSet }.flatMap { byId.getValue(it) }
        return Result(sorted, cyclic)
    }
}
