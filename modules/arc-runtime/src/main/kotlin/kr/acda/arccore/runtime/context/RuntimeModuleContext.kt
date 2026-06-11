package kr.acda.arccore.runtime.context

import kr.acda.arccore.api.module.MutableModuleContext
import kr.acda.arccore.runtime.context.access.ScopedCommandAccess
import kr.acda.arccore.runtime.context.access.ScopedListenerAccess
import kr.acda.arccore.runtime.context.access.ScopedServiceAccess
import kr.acda.arccore.runtime.context.async.AsyncRuntimeAccess
import kr.acda.arccore.runtime.context.scheduler.ModuleScheduler

interface RuntimeModuleContext : MutableModuleContext {
    val scheduler: ModuleScheduler
    val services: ScopedServiceAccess
    val commands: ScopedCommandAccess
    val listeners: ScopedListenerAccess
    val runtime: RuntimeFacade
    val asyncRuntime: AsyncRuntimeAccess?
    val isValid: Boolean
}
