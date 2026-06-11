package kr.acda.arccore.loader.metadata

import kr.acda.arccore.loader.metadata.validation.MetadataValidator
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Verifies that `@ModuleSpec(exports=...)` — surfaced in the manifest as `exports` — is
 * carried through into [kr.acda.arccore.api.module.ModuleDescription.exports], which the loader
 * uses to build each module's [kr.acda.arccore.loader.classloader.ModuleClassVisibility].
 */
class MetadataValidatorExportsTest {

    private fun manifest(exports: List<String>) = ArcModuleManifest(
        id = "demo-module",
        name = "Demo",
        version = "1.0.0",
        main = "com.example.DemoModule",
        exports = exports
    )

    @Test
    fun `exports are carried from manifest into the module description`() {
        val desc = MetadataValidator.validateToDescription(
            manifest(listOf("com.example.api", "com.example.spi"))
        )
        assertEquals(listOf("com.example.api", "com.example.spi"), desc.exports)
    }

    @Test
    fun `absent exports default to empty`() {
        val desc = MetadataValidator.validateToDescription(manifest(emptyList()))
        assertEquals(emptyList<String>(), desc.exports)
    }
}
