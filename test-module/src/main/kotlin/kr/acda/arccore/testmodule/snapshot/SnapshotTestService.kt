package kr.acda.arccore.testmodule.snapshot

import java.util.concurrent.ConcurrentHashMap

class SnapshotTestService {
    private val stateStore = ConcurrentHashMap<String, Long>()

    fun setValue(key: String, value: Long) { stateStore[key] = value }
    fun getValue(key: String): Long? = stateStore[key]
    fun getAllState(): Map<String, Long> = stateStore.toMap()
    fun size(): Int = stateStore.size

    fun populate(count: Int) {
        repeat(count) { i -> stateStore["key-$i"] = i.toLong() * 100 }
    }

    fun clear() { stateStore.clear() }
}
