package kr.acda.arccore.testmodule.reload

import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec
import kr.acda.arccore.testmodule.common.VerificationBuilder
import kr.acda.arccore.testmodule.common.logReport
import java.util.concurrent.atomic.AtomicInteger

@ModuleSpec(
    id = "reload-test-module",
    name = "Reload Test Module",
    version = "1.0.0",
    description = "Verifies reload-safe runtime and classloader cleanup"
)
class ReloadTestModule : BaseModule() {

    companion object {
        val loadCount = AtomicInteger(0)
        val enableCount = AtomicInteger(0)
        val disableCount = AtomicInteger(0)
        val unloadCount = AtomicInteger(0)
    }

    private var enabledClassLoader: ClassLoader? = null

    override fun onLoad(context: ModuleContext) {
        super.onLoad(context)
        loadCount.incrementAndGet()
    }

    override fun onEnable() {
        super.onEnable()
        val count = enableCount.incrementAndGet()
        enabledClassLoader = this.javaClass.classLoader

        val report = VerificationBuilder("reload-test-module")
            .check("enable-count-positive") { count > 0 }
            .check("classloader-assigned") { enabledClassLoader != null }
            .check("classloader-is-not-bootstrap") {
                enabledClassLoader != ClassLoader.getSystemClassLoader()
            }
            .check("context-accessible-after-reload") {
                context.description.id == "reload-test-module"
            }
            .check("cleanup-scope-fresh-on-reload") {
                !context.cleanupScope.isClosed
            }
            .check("state-is-enabled") {
                context.state.name == "ENABLED"
            }
            .build()

        logger.logReport(report)
        logger.info("[reload-test-module] Enable #$count — ClassLoader: ${enabledClassLoader?.javaClass?.simpleName}")

        context.cleanupScope.onClose {
            logger.info("[reload-test-module] cleanup — enable was #$count, should not run for old loads")
        }
    }

    override fun onDisable() {
        super.onDisable()
        disableCount.incrementAndGet()
        logger.info("[reload-test-module] Disable #${disableCount.get()}")
    }

    override fun onUnload() {
        super.onUnload()
        unloadCount.incrementAndGet()
        logger.info("[reload-test-module] Unload #${unloadCount.get()} — ClassLoader being released")
    }
}
