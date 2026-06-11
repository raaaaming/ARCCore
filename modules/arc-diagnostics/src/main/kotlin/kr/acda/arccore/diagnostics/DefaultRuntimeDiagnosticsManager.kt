package kr.acda.arccore.diagnostics

import kr.acda.arccore.api.lifecycle.LifecycleObserver
import kr.acda.arccore.diagnostics.lifecycle.DiagnosticsLifecycleObserver
import kr.acda.arccore.diagnostics.metrics.RuntimeMetricsCollector
import kr.acda.arccore.diagnostics.model.RuntimeMetrics
import kr.acda.arccore.diagnostics.model.RuntimeSnapshot
import kr.acda.arccore.diagnostics.reporting.DiagnosticsReporter
import kr.acda.arccore.diagnostics.snapshot.SnapshotBuilder
import kr.acda.arccore.diagnostics.tracking.DiagnosticsRegistry
import kr.acda.arccore.diagnostics.tracking.ModuleDiagnosticsEntry
import kr.acda.arccore.runtime.lifecycle.ModuleRuntime

class DefaultRuntimeDiagnosticsManager(
    private val runtime: ModuleRuntime
) : RuntimeDiagnosticsManager {

    private val registry = DiagnosticsRegistry()
    private val snapshotBuilder = SnapshotBuilder(runtime, registry)
    private val metricsCollector = RuntimeMetricsCollector(registry)
    private val reporter = DiagnosticsReporter()
    val lifecycleObserver: LifecycleObserver = DiagnosticsLifecycleObserver(registry)

    override fun takeSnapshot(): RuntimeSnapshot = snapshotBuilder.buildSnapshot()

    override fun collectMetrics(): RuntimeMetrics {
        val snapshot = takeSnapshot()
        return metricsCollector.collect(snapshot)
    }

    override fun getModuleEntry(moduleId: String): ModuleDiagnosticsEntry? =
        registry.getEntry(moduleId)

    override fun getReporter(): DiagnosticsReporter = reporter

    override fun shutdown() {
        runtime.removeLifecycleObserver(lifecycleObserver)
    }
}
