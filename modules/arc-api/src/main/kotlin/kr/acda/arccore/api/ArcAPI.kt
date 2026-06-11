package kr.acda.arccore.api

import kr.acda.arccore.api.command.CommandManager
import kr.acda.arccore.api.command.CommandRegistry
import kr.acda.arccore.api.di.Container
import kr.acda.arccore.api.event.EventManager
import kr.acda.arccore.api.module.ModuleManager
import kr.acda.arccore.api.registry.Registry
import kr.acda.arccore.api.service.ServiceRegistry

interface ArcAPI {
    val plugin: ArcPlugin
    val registry: Registry
    val moduleManager: ModuleManager
    val commandManager: CommandManager
    val eventManager: EventManager
    val container: Container
    val serviceRegistry: ServiceRegistry
    val commandRegistry: CommandRegistry
}
