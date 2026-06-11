package kr.acda.arccore.snapshot.runtime.lifecycle

fun interface SnapshotLifecycleObserver {
    fun onSnapshotEvent(event: SnapshotLifecycleEvent)
}
