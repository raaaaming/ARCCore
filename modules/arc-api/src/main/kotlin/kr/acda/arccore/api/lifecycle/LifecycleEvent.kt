package kr.acda.arccore.api.lifecycle

import kr.acda.arccore.api.module.ModuleContainerView
import kr.acda.arccore.api.module.ModuleState

data class LifecycleEvent(
    val container: ModuleContainerView,
    val type: LifecycleEventType,
    val previousState: ModuleState,
    val currentState: ModuleState,
    val cause: Throwable? = null,
    val timestamp: Long = System.nanoTime()
)
