package cc.arccore.test

import cc.arccore.api.module.ArcModuleAPI
import cc.arccore.api.module.BaseModule
import cc.arccore.api.module.ModuleContext
import cc.arccore.api.module.ModuleSpec

@ModuleSpec(
    id = "test-module",
    name = "Test Module",
    version = "1.0.0",
    description = "An example module for ARCCore",
    authors = ["ARCCore Team"]
)
class TestModule : BaseModule() {

    override fun onEnable() {
        // Module is now active
    }

    override fun onDisable() {
        // Cleanup resources
    }
}
