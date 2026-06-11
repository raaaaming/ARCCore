package kr.acda.arccore.core

import kr.acda.arccore.api.ArcAPI
import kr.acda.arccore.api.ArcPlugin
import kr.acda.arccore.api.command.CommandManager
import kr.acda.arccore.api.command.CommandRegistry
import kr.acda.arccore.api.di.Container
import kr.acda.arccore.api.event.EventManager
import kr.acda.arccore.api.module.ModuleManager
import kr.acda.arccore.api.registry.Registry
import kr.acda.arccore.api.service.ServiceRegistry
import kr.acda.arccore.command.CommandServiceImpl
import kr.acda.arccore.command.DefaultCommandRegistry
import kr.acda.arccore.core.module.ArcCoreModuleManager
import kr.acda.arccore.core.registry.DefaultRegistry
import kr.acda.arccore.di.ContainerImpl
import kr.acda.arccore.di.DefaultServiceRegistry
import kr.acda.arccore.event.EventServiceImpl

class ArcCoreAPI(
    override val plugin: ArcPlugin
) : ArcAPI {
    override val registry: Registry = DefaultRegistry()
    override lateinit var moduleManager: ModuleManager
    override val commandManager: CommandManager = CommandServiceImpl()
    override val eventManager: EventManager = EventServiceImpl()
    override val container: Container = ContainerImpl()
    override val serviceRegistry: ServiceRegistry = DefaultServiceRegistry()
    override val commandRegistry: CommandRegistry = DefaultCommandRegistry()
}
