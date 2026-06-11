package kr.acda.arccore.migration.runtime.migration

import kr.acda.arccore.migration.runtime.exception.TargetBootstrapException
import kr.acda.arccore.migration.runtime.model.MigrationContext
import kr.acda.arccore.migration.runtime.model.MigrationPhase
import kr.acda.arccore.migration.runtime.transport.RuntimeRelocationTransport
import kr.acda.arccore.migration.runtime.transport.TransportTransferResult
import kr.acda.arccore.migration.runtime.transfer.TargetNodeBootstrapper

internal class BootstrapTargetStage(
    private val transport: RuntimeRelocationTransport,
    private val targetBootstrapper: TargetNodeBootstrapper
) : MigrationStage {
    override val phase: MigrationPhase = MigrationPhase.BOOTSTRAP_TARGET

    override fun execute(context: MigrationContext): MigrationStageResult {
        return try {
            val snapshotData = (context.capturedSnapshot as? ByteArray) ?: ByteArray(0)
            val snapshotId = context.migrationId.value
            val transferResult = transport.transferSnapshot(context.targetNodeId, snapshotData, context.moduleId, snapshotId)
            if (transferResult is TransportTransferResult.Failure) {
                return MigrationStageResult.Failure(transferResult.error)
            }
            when (val bootstrapResult = targetBootstrapper.bootstrap(context)) {
                is TargetNodeBootstrapper.BootstrapOutcome.Success -> {
                    when (val readinessResult = targetBootstrapper.awaitReady(context.moduleId, context.targetNodeId)) {
                        is TargetNodeBootstrapper.ReadinessOutcome.Ready -> MigrationStageResult.Success
                        is TargetNodeBootstrapper.ReadinessOutcome.TimedOut ->
                            MigrationStageResult.Failure(
                                TargetBootstrapException(context.migrationId, context.targetNodeId, "Target readiness timed out for module '${context.moduleId}'")
                            )
                        is TargetNodeBootstrapper.ReadinessOutcome.Error ->
                            MigrationStageResult.Failure(readinessResult.error)
                    }
                }
                is TargetNodeBootstrapper.BootstrapOutcome.Failure ->
                    MigrationStageResult.Failure(bootstrapResult.error)
            }
        } catch (e: Exception) {
            MigrationStageResult.Failure(e)
        }
    }
}
