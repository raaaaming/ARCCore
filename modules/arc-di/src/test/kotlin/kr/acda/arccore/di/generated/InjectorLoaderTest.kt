package kr.acda.arccore.di.generated

import kr.acda.arccore.di.generated.injector.InjectorLoader
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class InjectorLoaderTest {

    @Test
    fun `load returns empty list when resource not present`() {
        // The test ClassLoader has no META-INF/arc/generated/injectors.list
        val result = InjectorLoader.load(InjectorLoaderTest::class.java.classLoader)
        assertTrue(result.isEmpty(), "Should return empty list when resource file is absent")
    }

    @Test
    fun `load uses module classloader`() {
        // Verify no NPE or exception from ClassLoader itself
        val cl = Thread.currentThread().contextClassLoader ?: ClassLoader.getSystemClassLoader()
        assertDoesNotThrow { InjectorLoader.load(cl) }
    }
}
