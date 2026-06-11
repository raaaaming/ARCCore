package kr.acda.arccore.di.generated.injector.lifecycle

import kr.acda.arccore.api.lifecycle.FilteredLifecycleObserver
import kr.acda.arccore.api.lifecycle.LifecycleEvent
import kr.acda.arccore.api.lifecycle.LifecycleEventType
import kr.acda.arccore.api.module.ClassLoaderHolder
import kr.acda.arccore.di.container.DefaultDIContainer

/**
 * Wires the generated DI system into the module lifecycle.
 *
 * On ENABLED: loads generated injectors from the module's ClassLoader and
 * registers them in a fresh [kr.acda.arccore.di.generated.injector.GeneratedObjectGraph]
 * inside [DefaultDIContainer].
 *
 * On UNLOADED / FAILED / DEPENDENCY_FAILED: tears down the graph,
 * invoking [kr.acda.arccore.api.di.generated.GeneratedInjector.cleanup] on every
 * cached instance. This guarantees no leaked object holds a reference into
 * the unloaded ClassLoader, making hot-reload safe.
 *
 * Register this observer alongside [kr.acda.arccore.di.lifecycle.DILifecycleManager]
 * in the module bootstrap so both the reflection-based and generated DI paths
 * are cleaned up on unload.
 */
class GeneratedDILifecycleManager(
    private val container: DefaultDIContainer
) : FilteredLifecycleObserver(
    LifecycleEventType.ENABLED,
    LifecycleEventType.UNLOADED,
    LifecycleEventType.FAILED,
    LifecycleEventType.DEPENDENCY_FAILED
) {

    override fun onAcceptedEvent(event: LifecycleEvent) {
        val moduleId = event.container.module.id
        when (event.type) {
            LifecycleEventType.ENABLED -> {
                val classLoader = (event.container.context as? ClassLoaderHolder)
                    ?.provideClassLoader() ?: return
                container.initializeGeneratedGraph(moduleId, classLoader)
            }
            else -> container.cleanupGeneratedGraph(moduleId)
        }
    }
}
