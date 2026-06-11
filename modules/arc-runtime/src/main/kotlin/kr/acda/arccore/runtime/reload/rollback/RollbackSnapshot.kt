package kr.acda.arccore.runtime.reload.rollback

import kr.acda.arccore.api.module.ModuleState

data class RollbackSnapshot(
    val moduleId: String,
    val stateBeforeReload: ModuleState,
    val capturedState: Map<String, Any?>?
)
