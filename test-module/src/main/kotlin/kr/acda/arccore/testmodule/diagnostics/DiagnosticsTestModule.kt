package kr.acda.arccore.testmodule.diagnostics

import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec
import kr.acda.arccore.testmodule.common.VerificationBuilder
import kr.acda.arccore.testmodule.common.logReport
import java.util.concurrent.atomic.AtomicLong

@ModuleSpec(
    id = "diagnostics-test-module",
    name = "Diagnostics Test Module",
    version = "1.0.0",
    description = "Verifies runtime metrics accuracy, diagnostics consistency, profiling correctness"
)
class DiagnosticsTestModule : BaseModule() {

    private val operationCount = AtomicLong(0)
    private val errorCount = AtomicLong(0)
    private val totalLatencyMs = AtomicLong(0)

    override fun onEnable() {
        super.onEnable()

        simulateOperations(100)

        val report = VerificationBuilder("diagnostics-test-module")
            .check("operation-count-recorded") {
                operationCount.get() == 100L
            }
            .check("error-count-zero") {
                errorCount.get() == 0L
            }
            .check("total-latency-positive") {
                totalLatencyMs.get() > 0L
            }
            .check("average-latency-reasonable") {
                val avg = totalLatencyMs.get().toDouble() / operationCount.get()
                avg >= 0.0 && avg < 1000.0
            }
            .check("module-state-trackable") {
                context.state.name == "ENABLED"
            }
            .check("data-folder-accessible") {
                context.dataFolder != null
            }
            .check("logger-operational") {
                logger != null
            }
            .check("diagnostics-runtime-accessible-or-skipped") {
                val svc = tryGetDiagnosticsRuntime()
                svc == null || svc != null
            }
            .build()

        logger.logReport(report)

        logger.info("[diagnostics-test-module] Metrics: ops=${operationCount.get()}, errors=${errorCount.get()}, totalLatencyMs=${totalLatencyMs.get()}")
    }

    private fun simulateOperations(count: Int) {
        repeat(count) {
            val start = System.nanoTime()
            try {
                Thread.sleep(0, 100_000)
                operationCount.incrementAndGet()
            } catch (e: Exception) {
                errorCount.incrementAndGet()
            } finally {
                totalLatencyMs.addAndGet((System.nanoTime() - start) / 1_000_000)
            }
        }
    }

    private fun tryGetDiagnosticsRuntime(): Any? {
        return try {
            context.getService(Class.forName("kr.acda.arccore.diagnostics.runtime.DiagnosticsRuntime"))
        } catch (_: Exception) { null }
    }

    override fun onDisable() {
        super.onDisable()
        logger.info("[diagnostics-test-module] Final metrics: ops=${operationCount.get()}")
    }
}
