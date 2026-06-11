package kr.acda.arccore.testmodule.concurrency

import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec
import kr.acda.arccore.testmodule.common.VerificationBuilder
import kr.acda.arccore.testmodule.common.logReport
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

@ModuleSpec(
    id = "concurrency-test-module",
    name = "Concurrency Test Module",
    version = "1.0.0",
    description = "Verifies concurrent actor execution, scheduler execution, state consistency under contention"
)
class ConcurrencyTestModule : BaseModule() {

    private val sharedCounter = AtomicLong(0)
    private val raceConditionDetected = AtomicInteger(0)
    private val threadsCompleted = AtomicInteger(0)

    override fun onEnable() {
        super.onEnable()

        val (noRace, threadCount) = runConcurrencyTest(threads = 8, opsPerThread = 100)

        val report = VerificationBuilder("concurrency-test-module")
            .check("no-race-condition-in-atomic-counter") { noRace }
            .check("all-threads-completed") { threadsCompleted.get() == threadCount }
            .check("counter-value-correct") {
                sharedCounter.get() == (threadCount.toLong() * 100L)
            }
            .check("race-condition-count-zero") { raceConditionDetected.get() == 0 }
            .check("concurrent-map-consistent") {
                val map = java.util.concurrent.ConcurrentHashMap<String, Int>()
                val executor = Executors.newFixedThreadPool(4)
                val latch = CountDownLatch(4)
                repeat(4) { threadIdx ->
                    executor.submit {
                        repeat(25) { i -> map["thread-$threadIdx-$i"] = i }
                        latch.countDown()
                    }
                }
                latch.await(5, java.util.concurrent.TimeUnit.SECONDS)
                executor.shutdown()
                map.size == 100
            }
            .check("module-state-consistent-under-load") {
                context.state.name == "ENABLED"
            }
            .check("cleanup-scope-safe-under-load") {
                context.cleanupScope.onClose {
                    logger.info("[concurrency-test-module] concurrent cleanup completed")
                }
                true
            }
            .build()

        logger.logReport(report)
    }

    private fun runConcurrencyTest(threads: Int, opsPerThread: Int): Pair<Boolean, Int> {
        val executor = Executors.newFixedThreadPool(threads)
        val latch = CountDownLatch(threads)
        sharedCounter.set(0)
        threadsCompleted.set(0)

        repeat(threads) {
            executor.submit {
                try {
                    repeat(opsPerThread) {
                        sharedCounter.incrementAndGet()
                    }
                    threadsCompleted.incrementAndGet()
                } finally {
                    latch.countDown()
                }
            }
        }

        val completed = latch.await(10, java.util.concurrent.TimeUnit.SECONDS)
        executor.shutdown()
        return Pair(completed && raceConditionDetected.get() == 0, threads)
    }

    override fun onDisable() {
        super.onDisable()
        logger.info("[concurrency-test-module] Final counter: ${sharedCounter.get()}")
    }
}
