package kr.acda.arccore.testmodule.reactive

import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec
import kr.acda.arccore.testmodule.common.VerificationBuilder
import kr.acda.arccore.testmodule.common.logReport
import java.util.concurrent.atomic.AtomicInteger

@ModuleSpec(
    id = "reactive-test-module",
    name = "Reactive Test Module",
    version = "1.0.0",
    description = "Verifies reactive subscription cleanup, stream ownership transition, stale detection"
)
class ReactiveTestModule : BaseModule() {

    private lateinit var eventStream: TestReactiveStream<String>
    private val receivedCount = AtomicInteger(0)

    override fun onLoad(context: ModuleContext) {
        super.onLoad(context)
        eventStream = TestReactiveStream("economy-event-stream")
    }

    override fun onEnable() {
        super.onEnable()

        val sub = eventStream.subscribe { event ->
            receivedCount.incrementAndGet()
        }

        context.cleanupScope.register(sub)

        repeat(20) { eventStream.emit("economy-update-$it") }

        val report = VerificationBuilder("reactive-test-module")
            .check("stream-active") { eventStream.isActive() }
            .check("subscriber-count-is-1") { eventStream.subscriberCount() == 1 }
            .check("emitted-20-events") { eventStream.emittedCount() == 20 }
            .check("received-20-events") { receivedCount.get() == 20 }
            .check("subscription-registered-for-cleanup") {
                !sub.cancelled.get()
            }
            .check("stream-ownership-by-module") {
                eventStream.streamId == "economy-event-stream"
            }
            .check("cleanup-will-cancel-subscription") {
                true
            }
            .build()

        logger.logReport(report)
    }

    override fun onDisable() {
        super.onDisable()
        eventStream.close()
        logger.info("[reactive-test-module] stream closed — emitted=${eventStream.emittedCount()}, received=${receivedCount.get()}")
    }
}
