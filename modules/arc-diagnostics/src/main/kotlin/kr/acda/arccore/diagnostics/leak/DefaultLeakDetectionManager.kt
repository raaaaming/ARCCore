package kr.acda.arccore.diagnostics.leak

import kr.acda.arccore.api.lifecycle.LifecycleObserver
import kr.acda.arccore.diagnostics.leak.integrity.RuntimeIntegrityValidator
import kr.acda.arccore.diagnostics.leak.lifecycle.LeakDetectionLifecycleObserver
import kr.acda.arccore.diagnostics.leak.model.LeakReport
import kr.acda.arccore.diagnostics.leak.model.UnloadVerificationResult
import kr.acda.arccore.diagnostics.leak.reporting.LeakReporter
import kr.acda.arccore.diagnostics.leak.resource.OrphanResourceDetector
import kr.acda.arccore.diagnostics.leak.tracking.LeakRecordRegistry
import kr.acda.arccore.diagnostics.leak.verification.UnloadVerifier
import kr.acda.arccore.diagnostics.leak.weakref.ClassLoaderLeakTracker
import kr.acda.arccore.runtime.lifecycle.ModuleRuntime

class DefaultLeakDetectionManager(
    private val runtime: ModuleRuntime
) : LeakDetectionManager {

    private val classLoaderTracker = ClassLoaderLeakTracker()
    private val leakRegistry = LeakRecordRegistry()
    private val orphanDetector = OrphanResourceDetector()
    private val reporter = LeakReporter()

    private val unloadVerifier = UnloadVerifier(
        classLoaderTracker = classLoaderTracker,
        orphanDetector = orphanDetector,
        leakRegistry = leakRegistry
    )

    private val integrityValidator = RuntimeIntegrityValidator(
        runtime = runtime,
        classLoaderTracker = classLoaderTracker
    )

    override val lifecycleObserver: LifecycleObserver = LeakDetectionLifecycleObserver(
        classLoaderTracker = classLoaderTracker,
        onUnloadedCallback = { moduleId ->
            // Cleanup orphan resource tracking after unload.
            // Verification is left to explicit calls (/arc leaks verify <id>).
            orphanDetector.cleanup(moduleId)
        }
    )

    override fun verifyUnload(moduleId: String, gcHint: Boolean): UnloadVerificationResult =
        unloadVerifier.verify(moduleId, gcHint)

    override fun getAllLeaks(): List<LeakReport> = leakRegistry.getAll()

    override fun getLeaksForModule(moduleId: String): List<LeakReport> =
        leakRegistry.getForModule(moduleId)

    override fun validateIntegrity(): List<LeakReport> = integrityValidator.validate()

    override fun recordLeak(report: LeakReport) {
        leakRegistry.record(report)
    }

    override fun clearModuleLeaks(moduleId: String) {
        leakRegistry.clearModule(moduleId)
        classLoaderTracker.remove(moduleId)
        orphanDetector.cleanup(moduleId)
    }

    override fun getReporter(): LeakReporter = reporter

    override fun shutdown() {
        runtime.removeLifecycleObserver(lifecycleObserver)
        leakRegistry.clear()
        orphanDetector.cleanupAll()
    }
}
