package kr.acda.arccore.migration.runtime.migration

import kr.acda.arccore.migration.runtime.coordination.MigrationRoutingSwitch
import kr.acda.arccore.migration.runtime.exception.RoutingSwitchException
import kr.acda.arccore.migration.runtime.model.MigrationContext
import kr.acda.arccore.migration.runtime.model.MigrationPhase

internal class SwitchRoutingStage(
    private val routingSwitch: MigrationRoutingSwitch
) : MigrationStage {
    override val phase: MigrationPhase = MigrationPhase.SWITCH_ROUTING

    override fun execute(context: MigrationContext): MigrationStageResult {
        return try {
            when (val outcome = routingSwitch.switchToTarget(context)) {
                is MigrationRoutingSwitch.RoutingSwitchOutcome.Switched -> {
                    context.rollbackAvailable = false
                    MigrationStageResult.Success
                }
                is MigrationRoutingSwitch.RoutingSwitchOutcome.Failed ->
                    MigrationStageResult.Failure(
                        RoutingSwitchException(context.migrationId, "Routing switch failed: ${outcome.error.message}", outcome.error)
                    )
            }
        } catch (e: Exception) {
            MigrationStageResult.Failure(e)
        }
    }
}
