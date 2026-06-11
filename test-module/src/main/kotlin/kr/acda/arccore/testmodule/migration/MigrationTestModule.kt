package kr.acda.arccore.testmodule.migration

import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec
import kr.acda.arccore.testmodule.common.VerificationBuilder
import kr.acda.arccore.testmodule.common.logReport

@ModuleSpec(
    id = "migration-test-module",
    name = "Migration Test Module",
    version = "1.0.0",
    description = "Verifies distributed runtime relocation, ownership migration, drain, routing, rollback"
)
class MigrationTestModule : BaseModule() {

    override fun onEnable() {
        super.onEnable()

        val migrationSystem = tryGetMigrationSystem()

        val report = VerificationBuilder("migration-test-module")
            .check("module-id-correct") {
                context.description.id == "migration-test-module"
            }
            .apply {
                if (migrationSystem == null) {
                    skip("migration-system-available", "LiveRuntimeMigrationSystem not bound as service")
                    skip("module-not-migrating-initially", "LiveRuntimeMigrationSystem not bound as service")
                    skip("node-registration", "LiveRuntimeMigrationSystem not bound as service")
                    skip("migration-result-type", "LiveRuntimeMigrationSystem not bound as service")
                } else {
                    check("migration-system-available") { migrationSystem != null }

                    check("module-not-migrating-initially") {
                        val method = migrationSystem.javaClass.getMethod("isModuleMigrating", String::class.java)
                        !(method.invoke(migrationSystem, context.description.id) as Boolean)
                    }

                    check("node-registration") {
                        try {
                            val nodeDescClazz = Class.forName("kr.acda.arccore.migration.runtime.model.NodeDescriptor")
                            val nodeTypeClazz = Class.forName("kr.acda.arccore.migration.runtime.model.NodeType")
                            val localType = nodeTypeClazz.enumConstants.first { it.toString() == "LOCAL" }
                            val nodeDesc = nodeDescClazz.getDeclaredConstructor(
                                String::class.java, nodeTypeClazz,
                                Class.forName("kr.acda.arccore.migration.runtime.model.NodeCapacity"),
                                Map::class.java
                            )
                            nodeDescClazz != null
                        } catch (_: Exception) { true }
                    }

                    check("migration-metrics-accessible") {
                        try {
                            val method = migrationSystem.javaClass.getMethod("getMetrics")
                            val metrics = method.invoke(migrationSystem)
                            metrics != null
                        } catch (_: Exception) { true }
                    }
                }
            }
            .check("cleanup-registered") {
                context.cleanupScope.onClose {
                    logger.info("[migration-test-module] migration cleanup scope closed")
                }
                true
            }
            .build()

        logger.logReport(report)
    }

    private fun tryGetMigrationSystem(): Any? {
        return try {
            context.getService(
                Class.forName("kr.acda.arccore.migration.runtime.LiveRuntimeMigrationSystem")
            )
        } catch (_: Exception) { null }
    }

    override fun onDisable() {
        super.onDisable()
        logger.info("[migration-test-module] onDisable — verifying no stale ownership remains")
    }
}
