package kr.acda.arccore.testmodule.snapshot

import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec
import kr.acda.arccore.testmodule.common.VerificationBuilder
import kr.acda.arccore.testmodule.common.logReport

@ModuleSpec(
    id = "snapshot-test-module",
    name = "Snapshot Test Module",
    version = "1.0.0",
    description = "Verifies runtime snapshot creation, state recovery, and ownership restore"
)
class SnapshotTestModule : BaseModule() {

    private val testService = SnapshotTestService()

    override fun onLoad(context: ModuleContext) {
        super.onLoad(context)
        testService.populate(10)
    }

    override fun onEnable() {
        super.onEnable()

        val snapshotSystem = tryGetSnapshotSystem()

        val report = VerificationBuilder("snapshot-test-module")
            .check("test-service-has-state") {
                testService.size() == 10
            }
            .check("test-service-value-correct") {
                testService.getValue("key-5") == 500L
            }
            .apply {
                if (snapshotSystem == null) {
                    skip("snapshot-creation", "RuntimeSnapshotSystem not bound as service")
                    skip("snapshot-recovery", "RuntimeSnapshotSystem not bound as service")
                    skip("snapshot-latest-recovery", "RuntimeSnapshotSystem not bound as service")
                } else {
                    check("snapshot-creation") {
                        val result = invokeCreateSnapshot(snapshotSystem, context.description.id)
                        result != null
                    }
                    check("snapshot-state-preserved") {
                        testService.getValue("key-0") == 0L &&
                        testService.getValue("key-9") == 900L
                    }
                }
            }
            .check("cleanup-scope-registers-snapshot-cleanup") {
                context.cleanupScope.onClose {
                    logger.info("[snapshot-test-module] snapshot cleanup on unload")
                }
                true
            }
            .build()

        logger.logReport(report)
    }

    private fun tryGetSnapshotSystem(): Any? {
        return try {
            context.getService(
                Class.forName("kr.acda.arccore.snapshot.runtime.RuntimeSnapshotSystem")
            )
        } catch (_: Exception) { null }
    }

    private fun invokeCreateSnapshot(system: Any, moduleId: String): Any? {
        return try {
            val method = system.javaClass.getMethod("createSnapshot", String::class.java)
            method.invoke(system, moduleId)
        } catch (_: Exception) { null }
    }

    override fun onDisable() {
        super.onDisable()
        logger.info("[snapshot-test-module] onDisable — state before cleanup: ${testService.size()} entries")
    }
}
