package kr.acda.arccore.loader.classloader

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Locks the export-prefix semantics that cross-module type access relies on: a class is
 * accessible to a dependent module only when its package matches one of the provider's
 * exported prefixes.
 */
class ModuleClassVisibilityTest {

    @Test
    fun `exported package prefix makes that package and its subpackages visible`() {
        val visibility = ModuleClassVisibility("provider", exportedPackages = setOf("com.example.api"))

        assertTrue(visibility.isExported("com.example.api.Service"))
        assertTrue(visibility.isExported("com.example.api.sub.Thing"))
        assertFalse(visibility.isExported("com.example.internal.Secret"))
    }

    @Test
    fun `nothing is exported by default`() {
        val visibility = ModuleClassVisibility.noneExported("provider")

        assertFalse(visibility.isExported("com.example.api.Service"))
    }
}
