package kr.acda.arccore.di.lifecycle

import kr.acda.arccore.api.di.DIContainer
import kr.acda.arccore.api.lifecycle.FilteredLifecycleObserver
import kr.acda.arccore.api.lifecycle.LifecycleEvent
import kr.acda.arccore.api.lifecycle.LifecycleEventType

class DILifecycleManager(
    private val container: DIContainer
) : FilteredLifecycleObserver(
    LifecycleEventType.UNLOADED,
    LifecycleEventType.FAILED,
    LifecycleEventType.DEPENDENCY_FAILED
) {
    override fun onAcceptedEvent(event: LifecycleEvent) {
        container.clearModule(event.container.module.id)
    }
}
