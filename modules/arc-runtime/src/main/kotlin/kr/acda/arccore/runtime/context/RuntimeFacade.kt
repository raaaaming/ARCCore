package kr.acda.arccore.runtime.context

import kr.acda.arccore.api.module.ModuleContainerView
import kr.acda.arccore.api.module.ModuleState
import kr.acda.arccore.runtime.resource.ResourceTracker
import kr.acda.arccore.runtime.unload.ModuleResourceTracker
import kr.acda.arccore.runtime.unload.ModuleTaskTracker

interface RuntimeFacade {
    val moduleId: String
    val container: ModuleContainerView
    fun currentState(): ModuleState
    fun trackedTaskCount(): Int
    fun trackedResourceKeys(): Set<String>
    fun resources(): ResourceTracker
}

class DefaultRuntimeFacade(
    override val container: ModuleContainerView,
    private val taskTracker: ModuleTaskTracker,
    private val resourceTracker: ModuleResourceTracker,
    private val ownershipTracker: ResourceTracker
) : RuntimeFacade {
    override val moduleId: String get() = container.module.id
    override fun currentState(): ModuleState = container.state
    override fun trackedTaskCount(): Int = taskTracker.getTrackedTaskCount()
    override fun trackedResourceKeys(): Set<String> = resourceTracker.getTrackedKeys()
    override fun resources(): ResourceTracker = ownershipTracker
}
