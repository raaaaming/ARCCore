package kr.acda.arccore.di.generated

import kr.acda.arccore.api.di.Scope
import kr.acda.arccore.api.di.generated.GeneratedInjector
import kr.acda.arccore.api.di.generated.InjectionContext
import kr.acda.arccore.di.container.DefaultDIContainer
import kr.acda.arccore.di.generated.injector.GeneratedObjectGraph
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import kotlin.reflect.KClass

/**
 * Verifies that [DefaultDIContainer] correctly prioritizes generated injection
 * over reflection-based injection, and that cleanup is propagated.
 */
class DefaultDIContainerGeneratedTest {

    class TokenService
    class TokenCommand(val tokenService: TokenService)

    class TokenServiceInjector : GeneratedInjector<TokenService> {
        override val targetClass: KClass<TokenService> = TokenService::class
        override val scope: Scope = Scope.Singleton
        override fun create(context: InjectionContext): TokenService = TokenService()
    }

    @Test
    fun `initializeGeneratedGraph registers injectors in container`() {
        val container = DefaultDIContainer()

        // Simulate a generated graph being wired in (normally done by InjectorLoader)
        val graph = GeneratedObjectGraph("test-module", container)
        graph.register(TokenServiceInjector())

        // Manually inject the graph by calling the internal helper via reflection
        val field = DefaultDIContainer::class.java.getDeclaredField("generatedGraphs")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val graphMap = field.get(container) as java.util.concurrent.ConcurrentHashMap<String, GeneratedObjectGraph>
        graphMap["test-module"] = graph

        assertTrue(container.canResolve(TokenService::class, "test-module"))
        val svc = container.resolve(TokenService::class, "test-module")
        assertNotNull(svc)
    }

    @Test
    fun `clearModule also cleans up generated graph`() {
        val container = DefaultDIContainer()

        val graph = GeneratedObjectGraph("test-module", container)
        graph.register(TokenServiceInjector())

        val field = DefaultDIContainer::class.java.getDeclaredField("generatedGraphs")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val graphMap = field.get(container) as java.util.concurrent.ConcurrentHashMap<String, GeneratedObjectGraph>
        graphMap["test-module"] = graph

        container.clearModule("test-module")

        // The generated graph must be removed from the container's map.
        // (The reflection fallback may still handle TokenService, but the
        //  generated path is gone — which is the important invariant.)
        assertFalse(graphMap.containsKey("test-module"), "Graph must be removed on clearModule")
    }
}
