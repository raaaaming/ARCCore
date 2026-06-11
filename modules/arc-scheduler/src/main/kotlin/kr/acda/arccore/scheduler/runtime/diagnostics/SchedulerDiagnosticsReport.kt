package kr.acda.arccore.scheduler.runtime.diagnostics

import kr.acda.arccore.scheduler.runtime.cancellation.CancellationRecord
import kr.acda.arccore.scheduler.runtime.ownership.OrphanTaskReport
import kr.acda.arccore.scheduler.runtime.task.ScheduledTask

data class SchedulerDiagnosticsReport(
    val moduleId: String,
    val metrics: TaskMetrics,
    val activeTasks: List<ScheduledTask>,
    val recentCancellations: List<CancellationRecord>,
    val orphanReport: OrphanTaskReport?
)
