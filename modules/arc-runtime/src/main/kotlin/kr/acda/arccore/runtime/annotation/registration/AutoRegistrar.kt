package kr.acda.arccore.runtime.annotation.registration

import kr.acda.arccore.api.module.ModuleContainerView
import kr.acda.arccore.runtime.annotation.scanner.ScanResult
import kotlin.reflect.KClass

interface AutoRegistrar {
    val handledAnnotation: KClass<out Annotation>
    fun register(result: ScanResult, owner: ModuleContainerView)
}
