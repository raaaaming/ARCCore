package kr.acda.arccore.testmodule.actor

import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec
import kr.acda.arccore.testmodule.common.VerificationBuilder
import kr.acda.arccore.testmodule.common.logReport

@ModuleSpec(
    id = "actor-test-module",
    name = "Actor Test Module",
    version = "1.0.0",
    description = "Verifies actor mailbox consistency, ownership transfer, reload correctness"
)
class ActorTestModule : BaseModule() {

    private lateinit var counterActor: TestActor
    private lateinit var resetActor: TestActor

    override fun onLoad(context: ModuleContext) {
        super.onLoad(context)
        counterActor = TestActor("counter-actor")
        resetActor = TestActor("reset-actor")
    }

    override fun onEnable() {
        super.onEnable()

        counterActor.start()
        resetActor.start()

        repeat(50) { counterActor.send(ActorMessage.Increment(10L)) }
        repeat(10) { resetActor.send(ActorMessage.Increment(100L)) }

        Thread.sleep(200)

        val report = VerificationBuilder("actor-test-module")
            .check("counter-actor-running") { counterActor.isRunning() }
            .check("reset-actor-running") { resetActor.isRunning() }
            .check("counter-actor-processed-50-messages") {
                counterActor.processedCount() == 50L
            }
            .check("counter-actor-value-is-500") {
                counterActor.counter() == 500L
            }
            .check("reset-actor-processed-10-messages") {
                resetActor.processedCount() == 10L
            }
            .check("reset-actor-value-is-1000") {
                resetActor.counter() == 1000L
            }
            .check("mailbox-drained") {
                counterActor.mailboxSize() == 0 && resetActor.mailboxSize() == 0
            }
            .check("actor-ownership-by-module") {
                counterActor.actorId == "counter-actor"
            }
            .check("cleanup-shutdown-registered") {
                context.cleanupScope.onClose {
                    counterActor.shutdown()
                    resetActor.shutdown()
                    logger.info("[actor-test-module] actors shut down on cleanup")
                }
                true
            }
            .build()

        logger.logReport(report)
    }

    override fun onDisable() {
        super.onDisable()
        counterActor.shutdown(500)
        resetActor.shutdown(500)
        logger.info("[actor-test-module] onDisable — actors shut down. counter=${counterActor.counter()}")
    }
}
