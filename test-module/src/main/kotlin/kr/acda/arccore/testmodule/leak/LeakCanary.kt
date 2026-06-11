package kr.acda.arccore.testmodule.leak

import java.lang.ref.WeakReference

class LeakCanary {
    private val trackedRefs = mutableListOf<Pair<String, WeakReference<Any>>>()

    fun track(name: String, obj: Any) {
        trackedRefs.add(Pair(name, WeakReference(obj)))
    }

    fun forceGc() {
        System.gc()
        System.runFinalization()
        System.gc()
    }

    fun checkLeaks(): List<String> {
        forceGc()
        Thread.sleep(50)
        forceGc()
        return trackedRefs.filter { it.second.get() != null }.map { it.first }
    }

    fun clear() { trackedRefs.clear() }
}
