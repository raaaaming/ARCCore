package kr.acda.arccore.diagnostics.lifecycle

import kr.acda.arccore.api.lifecycle.FilteredLifecycleObserver
import kr.acda.arccore.api.lifecycle.LifecycleEvent
import kr.acda.arccore.api.lifecycle.LifecycleEventType
import kr.acda.arccore.diagnostics.tracking.DiagnosticsRegistry

class DiagnosticsLifecycleObserver(
    private val registry: DiagnosticsRegistry
) : FilteredLifecycleObserver(
    LifecycleEventType.LOADED,
    LifecycleEventType.ENABLED,
    LifecycleEventType.DISABLED,
    LifecycleEventType.UNLOADED,
    LifecycleEventType.FAILED,
    LifecycleEventType.DEPENDENCY_FAILED
) {
    override fun onAcceptedEvent(event: LifecycleEvent) {
        val id = event.container.module.id
        when (event.type) {
            LifecycleEventType.LOADED -> registry.onModuleLoaded(id)
            LifecycleEventType.ENABLED -> registry.onModuleEnabled(id)
            LifecycleEventType.DISABLED -> { /* entry retained, enabledAt cleared is OK */ }
            LifecycleEventType.UNLOADED -> registry.onModuleUnloaded(id)
            LifecycleEventType.FAILED,
            LifecycleEventType.DEPENDENCY_FAILED -> registry.onModuleFailed(id)
        }
    }
}
