package kr.acda.arccore.migration.runtime.migration

import kr.acda.arccore.migration.runtime.integration.SnapshotMigrationIntegration
import kr.acda.arccore.migration.runtime.model.MigrationContext
import kr.acda.arccore.migration.runtime.model.MigrationPhase

internal class RestoreStateStage(
    private val snapshotIntegration: SnapshotMigrationIntegration
) : MigrationStage {
    override val phase: MigrationPhase = MigrationPhase.RESTORE_STATE

    override fun execute(context: MigrationContext): MigrationStageResult {
        return try {
            val result = snapshotIntegration.restoreOnTarget(context)
            context.restoreResult = result
            MigrationStageResult.Success
        } catch (e: Exception) {
            MigrationStageResult.Failure(e)
        }
    }
}
