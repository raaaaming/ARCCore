package kr.acda.arccore.loader.loader

import kr.acda.arccore.api.ArcAPI
import kr.acda.arccore.api.module.ClassLoaderHolder
import kr.acda.arccore.api.module.CleanupScope
import kr.acda.arccore.api.module.ConfigRuntimeMarker
import kr.acda.arccore.api.module.MutableModuleContext
import kr.acda.arccore.api.module.ModuleDescription
import kr.acda.arccore.api.module.ModuleLogger
import kr.acda.arccore.api.module.ModuleState
import kr.acda.arccore.api.module.StorageRuntime
import kr.acda.arccore.api.module.ArcModuleAPI
import kr.acda.arccore.loader.ModuleClassLoader
import java.nio.file.Path

class SimpleModuleContext(
    override val api: ArcAPI,
    override val module: ArcModuleAPI,
    override val logger: ModuleLogger,
    override val dataFolder: Path,
    override val description: ModuleDescription,
    override var state: ModuleState,
    override val cleanupScope: CleanupScope,
    override val storage: StorageRuntime = StorageRuntime.NOOP,
    override val config: ConfigRuntimeMarker = ConfigRuntimeMarker.NOOP,
    private val classLoader: ModuleClassLoader? = null
) : MutableModuleContext, ClassLoaderHolder {

    override fun <T : Any> getService(type: Class<T>): T? =
        api.serviceRegistry.get(type.kotlin) ?: api.container.getOrNull(type)

    override fun updateState(newState: ModuleState) {
        state = newState
    }

    override fun provideClassLoader(): ClassLoader? = classLoader
}
