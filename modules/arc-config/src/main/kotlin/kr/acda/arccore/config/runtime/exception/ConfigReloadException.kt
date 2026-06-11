package kr.acda.arccore.config.runtime.exception

class ConfigReloadException(val path: String, message: String, cause: Throwable? = null) : ConfigRuntimeException(message, cause)
