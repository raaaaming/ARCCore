package kr.acda.arccore.migration.runtime.migration

import kr.acda.arccore.migration.runtime.model.MigrationContext
import kr.acda.arccore.migration.runtime.model.MigrationPhase
import kr.acda.arccore.migration.runtime.ownership.RuntimeOwnershipRelocationCoordinator
import kr.acda.arccore.migration.runtime.state.MigrationSessionRegistry

internal class FinalizeMigrationStage(
    private val ownershipCoordinator: RuntimeOwnershipRelocationCoordinator,
    private val sessionRegistry: MigrationSessionRegistry
) : MigrationStage {
    override val phase: MigrationPhase = MigrationPhase.FINALIZE_MIGRATION

    override fun execute(context: MigrationContext): MigrationStageResult {
        return try {
            val assignResult = ownershipCoordinator.assignToTarget(context)
            context.transferStats.schedulerTasksRelocated += assignResult.assignedSchedulerTasks
            context.transferStats.eventSubscriptionsRelocated += assignResult.assignedEventSubscriptions
            context.transferStats.commandsRelocated += assignResult.assignedCommands
            sessionRegistry.complete(context.migrationId)
            MigrationStageResult.Success
        } catch (e: Exception) {
            MigrationStageResult.Failure(e)
        }
    }
}
