package kr.acda.arccore.config.runtime

import org.junit.jupiter.api.Test
import kotlin.test.assertNotNull

class ConfigRuntimeTest {

    @Test
    fun `ConfigRuntime NOOP does not throw on unloadAll and shutdown`() {
        val noop = ConfigRuntime.NOOP
        noop.unloadAll("test-module")
        noop.shutdown()
        assertNotNull(noop)
    }
}
