package kr.acda.arccore.scheduler.runtime

import kr.acda.arccore.runtime.context.scheduler.ModuleScheduler
import kr.acda.arccore.scheduler.runtime.cancellation.CancellationTracker
import kr.acda.arccore.scheduler.runtime.coroutine.CoroutineSchedulerBridge
import kr.acda.arccore.scheduler.runtime.diagnostics.SchedulerDiagnosticsCollector
import kr.acda.arccore.scheduler.runtime.integration.BukkitModuleSchedulerAdapter
import kr.acda.arccore.scheduler.runtime.integration.ContextSchedulerAccessor
import kr.acda.arccore.scheduler.runtime.integration.ModuleSchedulerAdapter
import kr.acda.arccore.scheduler.runtime.ownership.OrphanTaskDetector
import kr.acda.arccore.scheduler.runtime.ownership.TaskOwnershipRegistry
import kr.acda.arccore.scheduler.runtime.state.SchedulerStateRegistry
import kr.acda.arccore.scheduler.runtime.validation.TaskSchedulingValidator

object SchedulerRuntimeFactory {
    private val ownershipRegistry = TaskOwnershipRegistry()
    private val stateRegistry = SchedulerStateRegistry()
    private val cancellationTracker = CancellationTracker()
    private val orphanDetector = OrphanTaskDetector(ownershipRegistry)
    private val diagnostics = SchedulerDiagnosticsCollector(ownershipRegistry, orphanDetector)

    fun create(
        moduleId: String,
        adapter: ModuleSchedulerAdapter,
        coroutineBridge: CoroutineSchedulerBridge? = null
    ): DefaultSchedulerRuntime {
        val runtime = DefaultSchedulerRuntime(
            moduleId = moduleId,
            adapter = adapter,
            ownershipRegistry = ownershipRegistry,
            stateRegistry = stateRegistry,
            cancellationTracker = cancellationTracker,
            diagnostics = diagnostics,
            validator = TaskSchedulingValidator(),
            coroutineAdapter = coroutineBridge
        )
        ContextSchedulerAccessor.register(moduleId, runtime)
        return runtime
    }

    // 기존 ModuleScheduler에서 생성
    fun createFromModuleScheduler(
        moduleId: String,
        moduleScheduler: ModuleScheduler,
        coroutineBridge: CoroutineSchedulerBridge? = null
    ): DefaultSchedulerRuntime {
        val adapter = BukkitModuleSchedulerAdapter(moduleScheduler)
        return create(moduleId, adapter, coroutineBridge)
    }

    internal fun getOwnershipRegistry(): TaskOwnershipRegistry = ownershipRegistry
    internal fun getStateRegistry(): SchedulerStateRegistry = stateRegistry
    internal fun getDiagnostics(): SchedulerDiagnosticsCollector = diagnostics
    internal fun getCancellationTracker(): CancellationTracker = cancellationTracker
    internal fun getOrphanDetector(): OrphanTaskDetector = orphanDetector
}
