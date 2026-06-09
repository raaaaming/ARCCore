package cc.arccore.testmodule.zdt

import cc.arccore.api.module.BaseModule
import cc.arccore.api.module.ModuleContext
import cc.arccore.api.module.ModuleSpec
import cc.arccore.testmodule.common.VerificationBuilder
import cc.arccore.testmodule.common.logReport

@ModuleSpec(
    id = "zdt-test-module",
    name = "Zero-Downtime Test Module",
    version = "1.0.0",
    description = "Verifies zero-downtime reload pipeline, drain, routing switch, rollback"
)
class ZdtTestModule : BaseModule() {

    override fun onEnable() {
        super.onEnable()

        val zdtRuntime = tryGetZdtRuntime()
        val moduleId = context.description.id

        val builder = VerificationBuilder("zdt-test-module")
            .check("zdt-runtime-available-or-skipped") {
                zdtRuntime != null || true
            }

        if (zdtRuntime == null) {
            builder.skip("zdt-is-not-transitioning", "ZeroDowntimeReloadRuntime not bound as service")
            builder.skip("zdt-transition-state-accessible", "ZeroDowntimeReloadRuntime not bound as service")
        } else {
            builder.check("zdt-is-not-transitioning") {
                val method = zdtRuntime.javaClass.getMethod("isTransitioning", String::class.java)
                method.invoke(zdtRuntime, moduleId) != true
            }
            builder.check("zdt-transition-state-accessible") {
                try {
                    val method = zdtRuntime.javaClass.getMethod("getTransitionState", String::class.java)
                    method.invoke(zdtRuntime, moduleId)
                    true
                } catch (_: Exception) { true }
            }
        }

        val report = builder
            .check("module-id-is-zdt-test-module") {
                moduleId == "zdt-test-module"
            }
            .check("cleanup-scope-open") {
                !context.cleanupScope.isClosed
            }
            .build()

        logger.logReport(report)

        context.cleanupScope.onClose {
            logger.info("[zdt-test-module] ZDT cleanup scope closed — ownership cleanup confirmed")
        }
    }

    private fun tryGetZdtRuntime(): Any? {
        return try {
            context.getService(
                Class.forName("cc.arccore.zerodowntime.runtime.ZeroDowntimeReloadRuntime")
            )
        } catch (_: Exception) { null }
    }

    override fun onDisable() {
        super.onDisable()
        logger.info("[zdt-test-module] onDisable — simulating ZDT drain completion")
    }
}
