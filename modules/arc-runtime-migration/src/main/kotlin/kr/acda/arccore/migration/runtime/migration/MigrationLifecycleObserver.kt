package kr.acda.arccore.migration.runtime.migration

import kr.acda.arccore.migration.runtime.model.MigrationContext
import kr.acda.arccore.migration.runtime.model.MigrationPhase
import kr.acda.arccore.migration.runtime.model.MigrationResult

internal interface MigrationLifecycleObserver {
    fun onPhaseStarted(context: MigrationContext, phase: MigrationPhase) {}
    fun onPhaseCompleted(context: MigrationContext, phase: MigrationPhase) {}
    fun onPhaseFailed(context: MigrationContext, phase: MigrationPhase, error: Throwable) {}
    fun onMigrationCompleted(result: MigrationResult) {}
    fun onRollbackStarted(context: MigrationContext, failedPhase: MigrationPhase) {}
    fun onRollbackCompleted(context: MigrationContext, success: Boolean) {}
}
