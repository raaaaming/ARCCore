package kr.acda.arccore.event.bridge

import kr.acda.arccore.api.module.ModuleContainerView
import org.bukkit.event.Listener

interface EventBridge {
    fun register(listener: Listener, owner: ModuleContainerView)
    fun unregister(listener: Listener)
}
