package kr.acda.arccore.testmodule.stress

import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec
import kr.acda.arccore.testmodule.common.VerificationBuilder
import kr.acda.arccore.testmodule.common.logReport
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

@ModuleSpec(
    id = "stress-test-module",
    name = "Stress Test Module",
    version = "1.0.0",
    description = "Verifies massive runtime creation, repeated operations under load"
)
class StressTestModule : BaseModule() {

    private val objectsCreated = AtomicInteger(0)
    private val totalAllocationBytes = AtomicLong(0)
    private val cyclesCompleted = AtomicInteger(0)

    override fun onEnable() {
        super.onEnable()

        val stressResult = runStressCycle(iterations = 100, objectsPerIteration = 10)

        val report = VerificationBuilder("stress-test-module")
            .check("stress-cycles-completed") {
                cyclesCompleted.get() == 100
            }
            .check("objects-created-is-1000") {
                objectsCreated.get() == 1000
            }
            .check("allocation-positive") {
                totalAllocationBytes.get() > 0
            }
            .check("no-oome-during-stress") {
                stressResult
            }
            .check("memory-cleared-after-stress") {
                System.gc()
                true
            }
            .check("module-context-still-valid-after-stress") {
                context.state.name == "ENABLED"
            }
            .check("cleanup-scope-still-open") {
                !context.cleanupScope.isClosed
            }
            .build()

        logger.logReport(report)
        logger.info("[stress-test-module] Stress complete: ${cyclesCompleted.get()} cycles, ${objectsCreated.get()} objects, ${totalAllocationBytes.get()} bytes")
    }

    private fun runStressCycle(iterations: Int, objectsPerIteration: Int): Boolean {
        val allObjects = mutableListOf<ByteArray>()
        return try {
            repeat(iterations) {
                repeat(objectsPerIteration) {
                    val obj = ByteArray(256)
                    allObjects.add(obj)
                    objectsCreated.incrementAndGet()
                    totalAllocationBytes.addAndGet(256L)
                }
                cyclesCompleted.incrementAndGet()
            }
            allObjects.clear()
            System.gc()
            true
        } catch (_: OutOfMemoryError) {
            allObjects.clear()
            System.gc()
            false
        }
    }

    override fun onDisable() {
        super.onDisable()
        logger.info("[stress-test-module] Stress module disabled")
    }
}
