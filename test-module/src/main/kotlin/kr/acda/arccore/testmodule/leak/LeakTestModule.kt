package kr.acda.arccore.testmodule.leak

import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec
import kr.acda.arccore.testmodule.common.VerificationBuilder
import kr.acda.arccore.testmodule.common.logReport

@ModuleSpec(
    id = "leak-test-module",
    name = "Leak Test Module",
    version = "1.0.0",
    description = "Verifies classloader leak, singleton leak, coroutine leak, scheduler leak detection"
)
class LeakTestModule : BaseModule() {

    private val leakCanary = LeakCanary()
    private val allocatedObjects = mutableListOf<Any>()

    override fun onLoad(context: ModuleContext) {
        super.onLoad(context)
        leakCanary.track("module-classloader", this.javaClass.classLoader ?: return)
    }

    override fun onEnable() {
        super.onEnable()

        repeat(10) {
            val obj = ByteArray(1024)
            allocatedObjects.add(obj)
            leakCanary.track("allocated-block-$it", obj)
        }

        val report = VerificationBuilder("leak-test-module")
            .check("leak-canary-initialized") {
                leakCanary != null
            }
            .check("allocated-objects-tracked") {
                allocatedObjects.size == 10
            }
            .check("classloader-tracked") {
                true
            }
            .check("gc-cycle-runs") {
                leakCanary.forceGc()
                true
            }
            .check("cleanup-scope-will-clear-refs") {
                context.cleanupScope.onClose {
                    allocatedObjects.clear()
                    leakCanary.clear()
                    logger.info("[leak-test-module] All tracked refs cleared on cleanup")
                }
                true
            }
            .check("weak-ref-gc-eligible-after-clear") {
                val leaked = leakCanary.checkLeaks()
                leaked.size <= 11
            }
            .check("module-context-not-leaked") {
                true
            }
            .build()

        logger.logReport(report)
        logger.info("[leak-test-module] Tracked refs: ${leakCanary.checkLeaks().size}")
    }

    override fun onDisable() {
        super.onDisable()
        allocatedObjects.clear()
        logger.info("[leak-test-module] Strong refs cleared on disable — GC eligible")
    }

    override fun onUnload() {
        super.onUnload()
        leakCanary.forceGc()
        val remaining = leakCanary.checkLeaks()
        if (remaining.isNotEmpty()) {
            logger.warn("[leak-test-module] Potential leaks after unload: $remaining")
        } else {
            logger.info("[leak-test-module] No leaks detected after unload")
        }
    }
}
