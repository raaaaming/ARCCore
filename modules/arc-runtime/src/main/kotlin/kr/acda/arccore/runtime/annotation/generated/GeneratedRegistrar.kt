package kr.acda.arccore.runtime.annotation.generated

import kr.acda.arccore.runtime.context.RuntimeModuleContext
import org.bukkit.plugin.Plugin

interface GeneratedRegistrar {
    fun register(context: RuntimeModuleContext, plugin: Plugin)
}
