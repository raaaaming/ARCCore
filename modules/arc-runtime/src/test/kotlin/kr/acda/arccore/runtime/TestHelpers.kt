package kr.acda.arccore.runtime

import kr.acda.arccore.api.module.ArcModuleAPI
import kr.acda.arccore.api.module.CleanupScope
import kr.acda.arccore.api.module.ConfigRuntimeMarker
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleDescription
import kr.acda.arccore.api.module.ModuleDependency
import kr.acda.arccore.api.module.ModuleState
import kr.acda.arccore.api.module.StorageRuntime
import kr.acda.arccore.api.module.description.version.ModuleVersion

/**
 * 테스트용 최소 ArcModuleAPI 구현. Bukkit 의존성 없음.
 */
fun mockModule(
    id: String,
    dependencies: List<ModuleDependency> = emptyList()
): ArcModuleAPI = object : ArcModuleAPI {
    override val id = id
    override val description = ModuleDescription(
	    id = id,
	    name = id,
	    version = ModuleVersion(1, 0, 0),
	    description = "",
	    authors = emptyList(),
	    dependencies = dependencies,
	    softDependencies = emptyList(),
	    loadBefore = emptyList(),
	    mainClass = "",
	    apiVersion = "1.0",
	    website = "",
	    dependPlugins = listOf(""),
	    libraries = listOf("")
    )
    override fun onLoad(context: ModuleContext) {}
    override fun onEnable() {}
    override fun onDisable() {}
    override fun onUnload() {}
}

/**
 * onEnable() 호출 시 예외를 던지는 테스트용 모듈.
 */
fun faultyModule(id: String, error: Throwable = RuntimeException("intentional error")): ArcModuleAPI =
    object : ArcModuleAPI {
        override val id = id
        override val description = ModuleDescription(
	        id = id,
	        name = id,
	        version = ModuleVersion(1, 0, 0),
	        description = "",
	        authors = emptyList(),
	        dependencies = emptyList(),
	        softDependencies = emptyList(),
	        loadBefore = emptyList(),
	        mainClass = "",
	        apiVersion = "1.0",
	        website = "",
	        dependPlugins = listOf(""),
	        libraries = listOf("")
        )
        override fun onLoad(context: ModuleContext) {}
        override fun onEnable() { throw error }
        override fun onDisable() {}
        override fun onUnload() {}
    }

/**
 * 테스트용 최소 ModuleContext 구현.
 */
fun mockContext(module: ArcModuleAPI): ModuleContext = object : ModuleContext {
    override val api get() = error("not used in test")
    override val module = module
    override val logger get() = error("not used in test")
    override val dataFolder get() = error("not used in test")
    override val description = module.description
    override val state: ModuleState = ModuleState.LOADED
    override val cleanupScope: CleanupScope = NoOpCleanupScope
	override val storage: StorageRuntime
		get() = TODO("Not yet implemented")
	override val config: ConfigRuntimeMarker
		get() = TODO("Not yet implemented")

	override fun <T : Any> getService(type: Class<T>): T? = null
}

private object NoOpCleanupScope : CleanupScope {
    override val isClosed: Boolean = false
    override fun register(closeable: AutoCloseable) {}
    override fun onClose(action: () -> Unit) {}
    override fun register(key: String, closeable: AutoCloseable) {}
    override fun release(key: String) {}
    override fun close() {}
}
