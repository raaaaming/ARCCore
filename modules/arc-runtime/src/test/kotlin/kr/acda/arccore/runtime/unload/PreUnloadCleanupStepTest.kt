package kr.acda.arccore.runtime.unload

import kr.acda.arccore.api.module.CleanupScope
import kr.acda.arccore.api.module.ConfigRuntimeMarker
import kr.acda.arccore.api.module.ModuleContainer
import kr.acda.arccore.api.module.ModuleState
import kr.acda.arccore.api.module.StorageRuntime
import kr.acda.arccore.loader.unload.DefaultCleanupScope
import kr.acda.arccore.runtime.mockModule
import kr.acda.arccore.runtime.unload.cleanup.CleanupStepResult
import kr.acda.arccore.runtime.unload.cleanup.PreUnloadCleanupStep
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicBoolean

@Suppress("DEPRECATION")
class PreUnloadCleanupStepTest {

    private fun makeContext(cleanupScope: CleanupScope): CleanupContext {
        val module = mockModule("test-mod")
        val container = ModuleContainer(module)
        val ctx = object : kr.acda.arccore.api.module.ModuleContext {
            override val api get() = error("unused")
            override val module = module
            override val logger get() = error("unused")
            override val dataFolder get() = error("unused")
            override val description = module.description
            override val state = ModuleState.LOADED
            override val cleanupScope = cleanupScope
            override val storage: StorageRuntime
                get() = TODO("Not yet implemented")
            override val config: ConfigRuntimeMarker
                get() = TODO("Not yet implemented")

            override fun <T : Any> getService(type: Class<T>): T? = null
        }
        container.transitionToLoad(ctx)
        return CleanupContext.create(container, null)
    }

    @Test
    fun `closes cleanupScope on execution`() {
        val closed = AtomicBoolean(false)
        val scope = DefaultCleanupScope("test-mod")
        scope.onClose { closed.set(true) }
        val ctx = makeContext(scope)

        val result = PreUnloadCleanupStep().cleanup(ctx)

        assertTrue(closed.get())
        assertTrue(result is CleanupStepResult.Success)
    }

    @Test
    fun `skips when container has no context`() {
        val module = mockModule("orphan")
        val container = ModuleContainer(module)
        val ctx = CleanupContext.create(container, null)

        val result = PreUnloadCleanupStep().cleanup(ctx)

        assertTrue(result is CleanupStepResult.Skipped)
    }

    @Test
    fun `returns Failure when cleanupScope throws`() {
        val scope = object : CleanupScope {
            override val isClosed = false
            override fun register(closeable: AutoCloseable) {}
            override fun onClose(action: () -> Unit) {}
            override fun register(key: String, closeable: AutoCloseable) {}
            override fun release(key: String) {}
            override fun close() { throw RuntimeException("scope error") }
        }
        val ctx = makeContext(scope)

        val result = PreUnloadCleanupStep().cleanup(ctx)

        assertTrue(result is CleanupStepResult.Failure)
    }
}
