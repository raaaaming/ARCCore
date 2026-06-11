package kr.acda.arccore.snapshot.runtime.diagnostics

import kr.acda.arccore.snapshot.runtime.model.RecoveryResult
import kr.acda.arccore.snapshot.runtime.model.SnapshotCaptureResult
import kr.acda.arccore.snapshot.runtime.model.SnapshotMetrics

data class SnapshotDiagnosticsReport(
    val metrics: SnapshotMetrics,
    val activeRecoverySessions: Set<String>,
    val registeredSnapshotableRuntimes: Set<String>,
    val recentCaptureResults: List<SnapshotCaptureResult>,
    val recentRecoveryResults: List<RecoveryResult>
)
