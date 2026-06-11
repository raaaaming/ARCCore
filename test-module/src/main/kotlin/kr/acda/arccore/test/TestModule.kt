package kr.acda.arccore.test

import kr.acda.arccore.api.module.ArcModuleAPI
import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec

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
