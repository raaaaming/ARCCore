package kr.acda.arccore.loader.loader

import kr.acda.arccore.api.module.ClassLoaderHolder
import kr.acda.arccore.loader.ModuleClassLoader
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for [resolveDependencyClassLoaders] — wiring a module's ClassLoader to the
 * ClassLoaders of its already-loaded dependencies (Bug 3).
 */
class ResolveDependencyClassLoadersTest {

    private fun moduleLoader(id: String): ModuleClassLoader =
        ModuleClassLoader(moduleId = id, urls = emptyArray(), parent = javaClass.classLoader)

    private fun holder(classLoader: ClassLoader?): ClassLoaderHolder =
        object : ClassLoaderHolder {
            override fun provideClassLoader(): ClassLoader? = classLoader
        }

    @Test
    fun `resolves module class loaders for present dependencies preserving order`() {
        val a = moduleLoader("a")
        val b = moduleLoader("b")
        val holders = mapOf("a" to holder(a), "b" to holder(b))

        val result = resolveDependencyClassLoaders(listOf("a", "b")) { holders[it] }

        assertEquals(listOf(a, b), result)
    }

    @Test
    fun `skips dependencies that are not loaded`() {
        val a = moduleLoader("a")
        val result = resolveDependencyClassLoaders(listOf("a", "missing")) {
            if (it == "a") holder(a) else null
        }
        assertEquals(listOf(a), result)
    }

    @Test
    fun `skips dependency whose holder provides no class loader`() {
        val result = resolveDependencyClassLoaders(listOf("a")) { holder(null) }
        assertTrue(result.isEmpty())
    }

    @Test
    fun `skips dependency whose class loader is not a ModuleClassLoader`() {
        // The app class loader is not a ModuleClassLoader and must be filtered out.
        val result = resolveDependencyClassLoaders(listOf("a")) { holder(javaClass.classLoader) }
        assertTrue(result.isEmpty())
    }

    @Test
    fun `empty dependency list yields empty result`() {
        val result = resolveDependencyClassLoaders(emptyList()) { error("lookup must not be called") }
        assertTrue(result.isEmpty())
    }

    @Test
    fun `returns the exact loader instance provided by the holder`() {
        val a = moduleLoader("a")
        val result = resolveDependencyClassLoaders(listOf("a")) { holder(a) }
        assertEquals(1, result.size)
        assertSame(a, result[0])
    }
}
