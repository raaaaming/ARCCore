package kr.acda.arccore.loader.loader

import kr.acda.arccore.api.ArcAPI
import kr.acda.arccore.api.module.ArcModuleAPI
import kr.acda.arccore.api.module.ModuleContainerView
import kr.acda.arccore.api.module.ModuleDescription
import kr.acda.arccore.api.module.ModuleState
import kr.acda.arccore.api.module.MutableModuleContext
import kr.acda.arccore.loader.ModuleClassLoader
import java.nio.file.Path

interface ModuleContextFactory {
    fun create(
        api: ArcAPI,
        module: ArcModuleAPI,
        description: ModuleDescription,
        dataFolder: Path,
        classLoader: ModuleClassLoader?,
        owner: ModuleContainerView
    ): MutableModuleContext
}

class SimpleModuleContextFactory : ModuleContextFactory {
    override fun create(
        api: ArcAPI,
        module: ArcModuleAPI,
        description: ModuleDescription,
        dataFolder: Path,
        classLoader: ModuleClassLoader?,
        owner: ModuleContainerView
    ): MutableModuleContext = SimpleModuleContext(
        api = api,
        module = module,
        logger = SimpleModuleLogger(description.id),
        dataFolder = dataFolder,
        description = description,
        state = ModuleState.CREATED,
        cleanupScope = kr.acda.arccore.loader.unload.DefaultCleanupScope(description.id),
        classLoader = classLoader
    )
}
