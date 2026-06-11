package kr.acda.arccore.testmodule.distributed

import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec
import kr.acda.arccore.testmodule.common.VerificationBuilder
import kr.acda.arccore.testmodule.common.logReport
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@ModuleSpec(
    id = "distributed-test-module",
    name = "Distributed Test Module",
    version = "1.0.0",
    description = "Verifies remote runtime deployment, distributed scheduler, cluster ownership consistency"
)
class DistributedTestModule : BaseModule() {

    private val simulatedNodes = ConcurrentHashMap<String, FakeClusterNode>()
    private val routingTable = ConcurrentHashMap<String, String>()

    override fun onLoad(context: ModuleContext) {
        super.onLoad(context)
        simulatedNodes["node-a"] = FakeClusterNode("node-a")
        simulatedNodes["node-b"] = FakeClusterNode("node-b")
        routingTable["distributed-test-module"] = "node-a"
    }

    override fun onEnable() {
        super.onEnable()

        val nodeA = simulatedNodes["node-a"]!!
        val nodeB = simulatedNodes["node-b"]!!

        nodeA.registerModule("distributed-test-module")
        nodeA.simulateWork(30)

        val report = VerificationBuilder("distributed-test-module")
            .check("node-a-exists") { simulatedNodes.containsKey("node-a") }
            .check("node-b-exists") { simulatedNodes.containsKey("node-b") }
            .check("module-routed-to-node-a") {
                routingTable["distributed-test-module"] == "node-a"
            }
            .check("node-a-has-module") {
                nodeA.hasModule("distributed-test-module")
            }
            .check("node-b-does-not-have-module") {
                !nodeB.hasModule("distributed-test-module")
            }
            .check("node-a-work-processed") {
                nodeA.processedWork() >= 30
            }
            .check("routing-switch-simulation") {
                routingTable["distributed-test-module"] = "node-b"
                nodeB.registerModule("distributed-test-module")
                nodeA.unregisterModule("distributed-test-module")
                routingTable["distributed-test-module"] == "node-b" &&
                nodeB.hasModule("distributed-test-module") &&
                !nodeA.hasModule("distributed-test-module")
            }
            .check("cluster-ownership-consistent-after-switch") {
                simulatedNodes.values.count { it.hasModule("distributed-test-module") } == 1
            }
            .build()

        logger.logReport(report)

        context.cleanupScope.onClose {
            simulatedNodes.values.forEach { it.shutdown() }
            routingTable.clear()
            logger.info("[distributed-test-module] cluster nodes shut down")
        }
    }

    override fun onDisable() {
        super.onDisable()
        logger.info("[distributed-test-module] onDisable — routing: $routingTable")
    }
}

class FakeClusterNode(val nodeId: String) {
    private val modules = ConcurrentHashMap.newKeySet<String>()
    private val workCount = AtomicInteger(0)
    private val active = java.util.concurrent.atomic.AtomicBoolean(true)

    fun registerModule(moduleId: String) { modules.add(moduleId) }
    fun unregisterModule(moduleId: String) { modules.remove(moduleId) }
    fun hasModule(moduleId: String): Boolean = modules.contains(moduleId)
    fun simulateWork(count: Int) { workCount.addAndGet(count) }
    fun processedWork(): Int = workCount.get()
    fun shutdown() { active.set(false); modules.clear() }
}
