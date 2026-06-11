package kr.acda.arccore.config.runtime.integration

interface ClasspathConfigBridgePort {
    fun readClasspathResource(path: String): String?
}
