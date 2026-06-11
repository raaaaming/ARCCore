package kr.acda.arccore.diagnostics

import kr.acda.arccore.diagnostics.model.RuntimeMetrics
import kr.acda.arccore.diagnostics.model.RuntimeSnapshot
import kr.acda.arccore.diagnostics.reporting.DiagnosticsReporter
import kr.acda.arccore.diagnostics.tracking.ModuleDiagnosticsEntry

interface RuntimeDiagnosticsManager {
    fun takeSnapshot(): RuntimeSnapshot
    fun collectMetrics(): RuntimeMetrics
    fun getModuleEntry(moduleId: String): ModuleDiagnosticsEntry?
    fun getReporter(): DiagnosticsReporter
    fun shutdown()
}
