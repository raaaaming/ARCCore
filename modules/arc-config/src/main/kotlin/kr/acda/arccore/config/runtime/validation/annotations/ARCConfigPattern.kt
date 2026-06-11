package kr.acda.arccore.config.runtime.validation.annotations

@Target(AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.RUNTIME)
annotation class ARCConfigPattern(val regex: String)
