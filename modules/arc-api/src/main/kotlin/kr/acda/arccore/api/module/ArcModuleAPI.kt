package kr.acda.arccore.api.module

import kr.acda.arccore.api.exception.ModuleStateException

interface ArcModuleAPI {

    val id: String

    val description: ModuleDescription

    fun onLoad(context: ModuleContext)

    fun onEnable()

    fun onDisable()

    fun onUnload()
}
