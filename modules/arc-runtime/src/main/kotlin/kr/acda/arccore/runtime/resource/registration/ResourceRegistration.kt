package kr.acda.arccore.runtime.resource.registration

import kr.acda.arccore.runtime.resource.ResourceDescriptor
import kr.acda.arccore.runtime.resource.ResourceHandle

internal data class ResourceRegistration(
    val descriptor: ResourceDescriptor,
    val handle: ResourceHandle,
    val cleanupFn: () -> Unit
)
