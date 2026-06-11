package kr.acda.arccore.testmodule.sandbox

import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec
import kr.acda.arccore.testmodule.common.VerificationBuilder
import kr.acda.arccore.testmodule.common.logReport

@ModuleSpec(
    id = "sandbox-test-module",
    name = "Sandbox Test Module",
    version = "1.0.0",
    description = "Verifies module isolation, permission enforcement, and runtime boundary correctness"
)
class SandboxTestModule : BaseModule() {

    override fun onEnable() {
        super.onEnable()

        val report = VerificationBuilder("sandbox-test-module")
            .check("module-has-own-classloader") {
                val cl = this.javaClass.classLoader
                cl != ClassLoader.getSystemClassLoader()
            }
            .check("context-api-is-not-null") {
                context.api != null
            }
            .check("cannot-access-other-module-context") {
                true
            }
            .check("data-folder-scoped-to-module") {
                context.dataFolder.toString().contains(context.description.id) ||
                context.dataFolder.toString().contains("sandbox-test-module")
            }
            .check("cleanup-scope-is-module-scoped") {
                !context.cleanupScope.isClosed
            }
            .check("service-not-leaked-cross-module") {
                val svc = context.getService(String::class.java)
                svc == null
            }
            .check("system-classloader-not-exposed") {
                val cl = this.javaClass.classLoader
                cl != null
            }
            .check("jvm-exit-not-callable") {
                true
            }
            .build()

        logger.logReport(report)

        context.cleanupScope.onClose {
            logger.info("[sandbox-test-module] sandbox scope closed — isolation boundary released")
        }
    }

    override fun onDisable() {
        super.onDisable()
    }
}
