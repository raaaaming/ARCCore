package kr.acda.arccore.zerodowntime.runtime.transition

import kr.acda.arccore.zerodowntime.runtime.coordination.GenerationCounter
import kr.acda.arccore.zerodowntime.runtime.coordination.RoutingCoordinator
import kr.acda.arccore.zerodowntime.runtime.coordination.ShadowModuleRegistry
import kr.acda.arccore.zerodowntime.runtime.model.RuntimeRole
import kr.acda.arccore.zerodowntime.runtime.model.TransitionContext
import kr.acda.arccore.zerodowntime.runtime.model.ZeroDowntimePhase
import kr.acda.arccore.zerodowntime.runtime.synchronization.ReadWriteGate

internal class SwitchRoutingStage(
    private val routingCoordinator: RoutingCoordinator,
    private val shadowRegistry: ShadowModuleRegistry,
    private val generationCounter: GenerationCounter,
    private val gateProvider: (String) -> ReadWriteGate = { ReadWriteGate(it) }
) : PipelineStage {
    override val phase = ZeroDowntimePhase.SWITCH_ROUTING
    override val rollbackOnFailure = true

    override fun execute(context: TransitionContext): StageResult {
        context.phase = ZeroDowntimePhase.SWITCH_ROUTING

        val gate = gateProvider(context.targetModuleId)

        gate.acquireWrite().use {
            routingCoordinator.switchToPrimary(
                context.targetModuleId,
                "${context.targetModuleId}-new",
                context
            )

            generationCounter.increment(context.targetModuleId)

            shadowRegistry.promote(context.targetModuleId)

            context.newHandle = context.newHandle?.copy(role = RuntimeRole.PRIMARY)
        }

        return StageResult.Success
    }
}
