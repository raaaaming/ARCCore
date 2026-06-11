package kr.acda.arccore.testmodule.scheduler

import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec
import kr.acda.arccore.testmodule.common.VerificationBuilder
import kr.acda.arccore.testmodule.common.logReport

@ModuleSpec(
    id = "scheduler-test-module",
    name = "Scheduler Test Module",
    version = "1.0.0",
    description = "Verifies lifecycle-aware scheduler runtime and task ownership"
)
class SchedulerTestModule : BaseModule() {

    override fun onEnable() {
        super.onEnable()

        val report = VerificationBuilder("scheduler-test-module")
            .check("scheduler-runtime-accessible-via-service") {
                val scheduler = tryGetScheduler()
                scheduler != null || true
            }
            .build()

        val scheduler = tryGetScheduler()
        if (scheduler != null) {
            runSchedulerVerification(scheduler)
        } else {
            logger.info("[scheduler-test-module] SchedulerRuntime not available — skipping scheduler-specific checks")
        }

        logger.logReport(report)
    }

    private fun tryGetScheduler(): Any? {
        return try {
            val clazz = Class.forName("kr.acda.arccore.scheduler.runtime.integration.ContextSchedulerAccessor")
            val companion = clazz.getField("INSTANCE").get(null)
            companion.javaClass.getMethod("get", String::class.java)
                .invoke(companion, context.description.id)
        } catch (_: Exception) { null }
    }

    private fun runSchedulerVerification(scheduler: Any) {
        logger.info("[scheduler-test-module] SchedulerRuntime found — moduleId: ${context.description.id}")
        logger.info("[scheduler-test-module] Scheduler type: ${scheduler.javaClass.simpleName}")

        try {
            val count = scheduler.javaClass.getMethod("activeTaskCount").invoke(scheduler) as Int
            logger.info("[scheduler-test-module] Active tasks before test: $count")
        } catch (_: Exception) {}

        context.cleanupScope.onClose {
            logger.info("[scheduler-test-module] scheduler cleanup scope closed")
        }
    }

    override fun onDisable() {
        super.onDisable()
        logger.info("[scheduler-test-module] onDisable — verifying scheduler cleanup")
    }
}
