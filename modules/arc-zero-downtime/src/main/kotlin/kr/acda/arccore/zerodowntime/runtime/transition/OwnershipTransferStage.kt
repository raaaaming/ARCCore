package kr.acda.arccore.zerodowntime.runtime.transition

import kr.acda.arccore.zerodowntime.runtime.model.TransitionContext
import kr.acda.arccore.zerodowntime.runtime.model.ZeroDowntimePhase
import kr.acda.arccore.zerodowntime.runtime.ownership.OwnershipTransferCoordinator

internal class OwnershipTransferStage(
    private val coordinator: OwnershipTransferCoordinator
) : PipelineStage {
    override val phase = ZeroDowntimePhase.OWNERSHIP_TRANSFER
    override val rollbackOnFailure = true

    override fun execute(context: TransitionContext): StageResult {
        context.phase = ZeroDowntimePhase.OWNERSHIP_TRANSFER

        return try {
            coordinator.transfer(context)
            StageResult.Success
        } catch (e: Exception) {
            StageResult.Failure(e)
        }
    }
}
