package kr.acda.arccore.config.runtime.validation

interface ConfigValidator<T : Any> {
    fun validate(value: T): ValidationResult
}
