package kr.acda.arccore.snapshot.runtime.recovery

import kr.acda.arccore.snapshot.runtime.model.RecoveryContext
import kr.acda.arccore.snapshot.runtime.model.RecoveryPhase
import kr.acda.arccore.snapshot.runtime.state.RecoverySessionRegistry

internal class FinalizeRecoveryStage(
    private val sessionRegistry: RecoverySessionRegistry
) : RecoveryPipelineStage {
    override val phase = RecoveryPhase.FINALIZE_RECOVERY
    override val rollbackOnFailure = false

    override fun execute(context: RecoveryContext): RecoveryStageResult {
        context.phase = RecoveryPhase.FINALIZE_RECOVERY
        context.rollbackAvailable = false
        sessionRegistry.complete(context.targetRuntimeId)
        return RecoveryStageResult.Success
    }
}
