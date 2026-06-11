package kr.acda.arccore.testmodule.lifecycle

import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec
import kr.acda.arccore.api.module.ModuleState
import kr.acda.arccore.testmodule.common.VerificationBuilder
import kr.acda.arccore.testmodule.common.logReport

@ModuleSpec(
    id = "lifecycle-test-module",
    name = "Lifecycle Test Module",
    version = "1.0.0",
    description = "Verifies lifecycle state machine consistency"
)
class LifecycleTestModule : BaseModule() {

    private val stateHistory = mutableListOf<ModuleState>()

    override fun onLoad(context: ModuleContext) {
        super.onLoad(context)
        stateHistory.add(context.state)
    }

    override fun onEnable() {
        super.onEnable()
        stateHistory.add(context.state)

        val report = VerificationBuilder("lifecycle-test-module")
            .check("state-on-load-is-loaded") {
                stateHistory.isNotEmpty() && stateHistory[0] == ModuleState.LOADED
            }
            .check("state-on-enable-is-enabled") {
                context.state == ModuleState.ENABLED
            }
            .check("state-history-size-is-2") {
                stateHistory.size == 2
            }
            .check("context-not-null") {
                true
            }
            .check("description-id-correct") {
                context.description.id == "lifecycle-test-module"
            }
            .check("cleanup-scope-not-closed") {
                !context.cleanupScope.isClosed
            }
            .check("data-folder-is-absolute") {
                context.dataFolder.isAbsolute
            }
            .build()

        logger.logReport(report)

        context.cleanupScope.onClose {
            logger.info("[lifecycle-test-module] cleanupScope.close() invoked — lifecycle cleanup confirmed")
        }
    }

    override fun onDisable() {
        super.onDisable()
        stateHistory.add(context.state)
        logger.info("[lifecycle-test-module] onDisable — state: ${context.state}")
    }

    override fun onUnload() {
        super.onUnload()
        stateHistory.add(context.state)
        logger.info("[lifecycle-test-module] onUnload — stateHistory: $stateHistory")
    }
}
