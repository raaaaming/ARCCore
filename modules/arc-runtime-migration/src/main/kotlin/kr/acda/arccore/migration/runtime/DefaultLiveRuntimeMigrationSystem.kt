package kr.acda.arccore.migration.runtime

import kr.acda.arccore.migration.runtime.cleanup.MigrationCleanupManager
import kr.acda.arccore.migration.runtime.cleanup.MigrationSnapshotCleaner
import kr.acda.arccore.migration.runtime.coordination.MigrationGenerationCounter
import kr.acda.arccore.migration.runtime.coordination.MigrationNodeRegistry
import kr.acda.arccore.migration.runtime.coordination.MigrationRoutingSwitch
import kr.acda.arccore.migration.runtime.diagnostics.MigrationDiagnosticsCollector
import kr.acda.arccore.migration.runtime.draining.MigrationDrainCoordinator
import kr.acda.arccore.migration.runtime.exception.MigrationAlreadyActiveException
import kr.acda.arccore.migration.runtime.integration.SnapshotMigrationIntegration
import kr.acda.arccore.migration.runtime.lifecycle.MigrationLifecycleEvent
import kr.acda.arccore.migration.runtime.lifecycle.MigrationLifecycleObserver
import kr.acda.arccore.migration.runtime.migration.BeginDrainingStage
import kr.acda.arccore.migration.runtime.migration.BootstrapTargetStage
import kr.acda.arccore.migration.runtime.migration.CleanupSourceStage
import kr.acda.arccore.migration.runtime.migration.FinalizeMigrationStage
import kr.acda.arccore.migration.runtime.migration.MigrationPipeline
import kr.acda.arccore.migration.runtime.migration.PrepareMigrationStage
import kr.acda.arccore.migration.runtime.migration.RestoreStateStage
import kr.acda.arccore.migration.runtime.migration.SnapshotStateStage
import kr.acda.arccore.migration.runtime.migration.SwitchRoutingStage
import kr.acda.arccore.migration.runtime.migration.TransferOwnershipStage
import kr.acda.arccore.migration.runtime.migration.ValidateTargetStage
import kr.acda.arccore.migration.runtime.model.MigrationContext
import kr.acda.arccore.migration.runtime.model.MigrationId
import kr.acda.arccore.migration.runtime.model.MigrationMetrics
import kr.acda.arccore.migration.runtime.model.MigrationPhase
import kr.acda.arccore.migration.runtime.model.MigrationResult
import kr.acda.arccore.migration.runtime.model.NodeDescriptor
import kr.acda.arccore.migration.runtime.ownership.RuntimeOwnershipRelocationCoordinator
import kr.acda.arccore.migration.runtime.rollback.MigrationRollbackManager
import kr.acda.arccore.migration.runtime.state.MigrationSession
import kr.acda.arccore.migration.runtime.state.MigrationSessionRegistry
import kr.acda.arccore.migration.runtime.synchronization.MigrationTransitionLock
import kr.acda.arccore.migration.runtime.transfer.TargetNodeBootstrapper
import kr.acda.arccore.migration.runtime.transport.RuntimeRelocationTransport
import kr.acda.arccore.migration.runtime.validation.MigrationTargetValidator
import java.util.concurrent.CopyOnWriteArrayList

class DefaultLiveRuntimeMigrationSystem internal constructor(
    private val transport: RuntimeRelocationTransport,
    private val sessionRegistry: MigrationSessionRegistry,
    private val nodeRegistry: MigrationNodeRegistry,
    private val transitionLock: MigrationTransitionLock,
    private val diagnosticsCollector: MigrationDiagnosticsCollector,
    private val snapshotIntegration: SnapshotMigrationIntegration
) : LiveRuntimeMigrationSystem {

    constructor(transport: RuntimeRelocationTransport) : this(
        transport = transport,
        sessionRegistry = MigrationSessionRegistry(),
        nodeRegistry = MigrationNodeRegistry(),
        transitionLock = MigrationTransitionLock(),
        diagnosticsCollector = MigrationDiagnosticsCollector(),
        snapshotIntegration = SnapshotMigrationIntegration()
    )
    private val observers = CopyOnWriteArrayList<MigrationLifecycleObserver>()
    private val generationCounter = MigrationGenerationCounter()
    private val ownershipCoordinator = RuntimeOwnershipRelocationCoordinator()
    private val drainCoordinator = MigrationDrainCoordinator()
    private val routingSwitch = MigrationRoutingSwitch(generationCounter)
    private val cleanupManager = MigrationCleanupManager(MigrationSnapshotCleaner(), drainCoordinator)
    private val targetValidator = MigrationTargetValidator(nodeRegistry, transport)
    private val targetBootstrapper = TargetNodeBootstrapper(transport)
    private val rollbackManager = MigrationRollbackManager(drainCoordinator, ownershipCoordinator)

    override fun migrate(sourceNodeId: String, targetNodeId: String, moduleId: String): MigrationResult {
        if (!transitionLock.tryLock(moduleId)) {
            return MigrationResult.Failure(
                MigrationId.generate(moduleId), moduleId, MigrationPhase.IDLE,
                MigrationAlreadyActiveException(moduleId), false
            )
        }
        val context = MigrationContext(MigrationId.generate(moduleId), moduleId, sourceNodeId, targetNodeId)
        return try {
            if (!sessionRegistry.begin(context)) {
                return MigrationResult.Failure(
                    context.migrationId, moduleId, MigrationPhase.IDLE,
                    MigrationAlreadyActiveException(moduleId), false
                )
            }
            val pipeline = buildPipeline(context)
            notify(MigrationLifecycleEvent.MigrationStarted(context.migrationId, moduleId, sourceNodeId, targetNodeId))
            pipeline.execute(context)
        } finally {
            transitionLock.unlock(moduleId)
        }
    }

    private fun buildPipeline(@Suppress("UNUSED_PARAMETER") context: MigrationContext): MigrationPipeline {
        val pipelineObservers = buildPipelineObservers()
        val stages = listOf(
            PrepareMigrationStage(sessionRegistry, nodeRegistry),
            ValidateTargetStage(targetValidator, transport),
            BeginDrainingStage(drainCoordinator),
            SnapshotStateStage(snapshotIntegration),
            TransferOwnershipStage(ownershipCoordinator),
            BootstrapTargetStage(transport, targetBootstrapper),
            RestoreStateStage(snapshotIntegration),
            SwitchRoutingStage(routingSwitch),
            FinalizeMigrationStage(ownershipCoordinator, sessionRegistry),
            CleanupSourceStage(cleanupManager)
        )
        return MigrationPipeline(stages, rollbackManager, pipelineObservers)
    }

    private fun buildPipelineObservers(): List<kr.acda.arccore.migration.runtime.migration.MigrationLifecycleObserver> {
        val allLifecycleObservers = observers + listOf(diagnosticsCollector as MigrationLifecycleObserver)
        return allLifecycleObservers.map { lifecycleObserver ->
            object : kr.acda.arccore.migration.runtime.migration.MigrationLifecycleObserver {
                override fun onMigrationCompleted(result: MigrationResult) {
                    val event = when (result) {
                        is MigrationResult.Success -> MigrationLifecycleEvent.MigrationCompleted(
                            result.migrationId, result.moduleId, result.totalDurationMs
                        )
                        is MigrationResult.Failure -> MigrationLifecycleEvent.MigrationFailed(
                            result.migrationId, result.moduleId, result.error, result.phase
                        )
                        is MigrationResult.Aborted -> MigrationLifecycleEvent.MigrationAborted(
                            result.migrationId, result.moduleId, result.phase, result.reason
                        )
                    }
                    try { lifecycleObserver.onMigrationEvent(event) } catch (_: Exception) {}
                }

                override fun onRollbackCompleted(context: MigrationContext, success: Boolean) {
                    val event = MigrationLifecycleEvent.MigrationRolledBack(
                        context.migrationId, context.moduleId, context.phase, success
                    )
                    try { lifecycleObserver.onMigrationEvent(event) } catch (_: Exception) {}
                }
            }
        }
    }

    override fun migrateAll(sourceNodeId: String, targetNodeId: String, moduleIds: List<String>): Map<String, MigrationResult> {
        return moduleIds.associateWith { migrate(sourceNodeId, targetNodeId, it) }
    }

    override fun getSession(migrationId: MigrationId): MigrationSession? {
        val ctx = sessionRegistry.getContext(migrationId) ?: return null
        return sessionRegistry.toSession(ctx)
    }

    override fun getActiveSessions(): List<MigrationSession> =
        sessionRegistry.getAllActive().map { sessionRegistry.toSession(it) }

    override fun isModuleMigrating(moduleId: String): Boolean = sessionRegistry.isModuleMigrating(moduleId)

    override fun registerNode(node: NodeDescriptor) { nodeRegistry.register(node) }

    override fun unregisterNode(nodeId: String) { nodeRegistry.unregister(nodeId) }

    override fun getRegisteredNodes(): List<NodeDescriptor> = nodeRegistry.all()

    override fun getCurrentPhase(migrationId: MigrationId): MigrationPhase? =
        sessionRegistry.getContext(migrationId)?.phase

    override fun abortMigration(migrationId: MigrationId): Boolean {
        val ctx = sessionRegistry.getContext(migrationId) ?: return false
        ctx.abortRequested = true
        return true
    }

    override fun getMetrics(): MigrationMetrics = diagnosticsCollector.collectCurrentMetrics()

    override fun addObserver(observer: MigrationLifecycleObserver) { observers.add(observer) }

    override fun removeObserver(observer: MigrationLifecycleObserver) { observers.remove(observer) }

    private fun notify(event: MigrationLifecycleEvent) {
        observers.forEach { try { it.onMigrationEvent(event) } catch (_: Exception) {} }
        try { diagnosticsCollector.onMigrationEvent(event) } catch (_: Exception) {}
    }
}
