package kr.acda.arccore.event.lifecycle

import kr.acda.arccore.api.lifecycle.FilteredLifecycleObserver
import kr.acda.arccore.api.lifecycle.LifecycleEvent
import kr.acda.arccore.api.lifecycle.LifecycleEventType
import kr.acda.arccore.event.listener.ListenerRegistry

class ListenerLifecycleManager(
    private val registry: ListenerRegistry
) : FilteredLifecycleObserver(
    LifecycleEventType.UNLOADED,
    LifecycleEventType.FAILED,
    LifecycleEventType.DEPENDENCY_FAILED
) {

    override fun onAcceptedEvent(event: LifecycleEvent) {
        registry.unregisterAll(event.container)
    }
}
