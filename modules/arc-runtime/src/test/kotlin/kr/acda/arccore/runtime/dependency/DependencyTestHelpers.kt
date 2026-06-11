package kr.acda.arccore.runtime.dependency

import kr.acda.arccore.api.module.ArcModuleAPI
import kr.acda.arccore.api.module.ModuleContainerView
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleDescription
import kr.acda.arccore.api.module.ModuleDependency
import kr.acda.arccore.api.module.ModuleState
import kr.acda.arccore.api.module.description.version.ModuleVersion
import kr.acda.arccore.api.module.description.version.VersionRange

fun mockContainer(
    id: String,
    version: ModuleVersion = ModuleVersion(1, 0, 0),
    hardDeps: List<ModuleDependency> = emptyList(),
    softDeps: List<ModuleDependency> = emptyList(),
    state: ModuleState = ModuleState.LOADED
): ModuleContainerView {
    val module = object : ArcModuleAPI {
        override val id = id
        override val description = ModuleDescription(
	        id = id, name = id, version = version,
	        description = "", authors = emptyList(),
	        dependencies = hardDeps,
	        softDependencies = softDeps,
	        loadBefore = emptyList(), mainClass = "", apiVersion = "1.0", website = "",
	        dependPlugins = listOf(""),
	        libraries = listOf("")
        )
        override fun onLoad(context: ModuleContext) {}
        override fun onEnable() {}
        override fun onDisable() {}
        override fun onUnload() {}
    }
    return object : ModuleContainerView {
        override val module = module
        override val state = state
        override val failureCause: Throwable? = null
        override val context: ModuleContext? = null
    }
}

fun hardDep(id: String, versionRange: VersionRange? = null): ModuleDependency =
    ModuleDependency(id = id, versionRange = versionRange, optional = false)

fun softDep(id: String, versionRange: VersionRange? = null): ModuleDependency =
    ModuleDependency(id = id, versionRange = versionRange, optional = true)
