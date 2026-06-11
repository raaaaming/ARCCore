package kr.acda.arccore.di.generated

import kr.acda.arccore.api.di.Scope
import kr.acda.arccore.api.di.exception.ObjectGraphException
import kr.acda.arccore.api.di.generated.GeneratedInjector
import kr.acda.arccore.api.di.generated.InjectionContext
import kr.acda.arccore.di.container.DefaultDIContainer
import kr.acda.arccore.di.generated.injector.GeneratedObjectGraph
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.reflect.KClass

class GeneratedObjectGraphTest {

    // ── Test fixtures ─────────────────────────────────────────────────────────

    class ServiceA
    class ServiceB(val a: ServiceA)
    class ServiceC(val b: ServiceB)

    class InjectorA : GeneratedInjector<ServiceA> {
        override val targetClass: KClass<ServiceA> = ServiceA::class
        override val scope: Scope = Scope.Transient
        override fun create(context: InjectionContext): ServiceA = ServiceA()
    }

    class InjectorB : GeneratedInjector<ServiceB> {
        override val targetClass: KClass<ServiceB> = ServiceB::class
        override val scope: Scope = Scope.Transient
        override fun create(context: InjectionContext): ServiceB =
            ServiceB(context.resolve(ServiceA::class))
    }

    class SingletonInjectorA : GeneratedInjector<ServiceA> {
        override val targetClass: KClass<ServiceA> = ServiceA::class
        override val scope: Scope = Scope.Singleton
        override fun create(context: InjectionContext): ServiceA = ServiceA()
    }

    class ModuleScopedInjectorA : GeneratedInjector<ServiceA> {
        override val targetClass: KClass<ServiceA> = ServiceA::class
        override val scope: Scope = Scope.Module
        override fun create(context: InjectionContext): ServiceA = ServiceA()
    }

    private fun emptyParent(): DefaultDIContainer = DefaultDIContainer()

    private fun graph(moduleId: String = "test") =
        GeneratedObjectGraph(moduleId, emptyParent())

    // ── Tests ─────────────────────────────────────────────────────────────────

    @Test
    fun `transient injector creates new instance on every resolve`() {
        val g = graph()
        g.register(InjectorA())

        val first = g.resolve(ServiceA::class)
        val second = g.resolve(ServiceA::class)

        assertNotSame(first, second, "Transient scope must return different instances")
    }

    @Test
    fun `singleton injector returns same instance`() {
        val g = graph()
        g.register(SingletonInjectorA())

        val first = g.resolve(ServiceA::class)
        val second = g.resolve(ServiceA::class)

        assertSame(first, second, "Singleton scope must return same instance")
    }

    @Test
    fun `module-scoped injector returns same instance within graph`() {
        val g = graph()
        g.register(ModuleScopedInjectorA())

        val first = g.resolve(ServiceA::class)
        val second = g.resolve(ServiceA::class)

        assertSame(first, second, "Module scope must return same instance within a graph")
    }

    @Test
    fun `graph resolves transitive dependency`() {
        val g = graph()
        g.register(InjectorA())
        g.register(InjectorB())

        val b = g.resolve(ServiceB::class)

        assertNotNull(b.a)
    }

    @Test
    fun `isRegistered returns true for registered type`() {
        val g = graph()
        g.register(InjectorA())

        assertTrue(g.isRegistered(ServiceA::class))
        assertFalse(g.isRegistered(ServiceB::class))
    }

    @Test
    fun `resolve throws ObjectGraphException for unknown type when parent cannot resolve`() {
        // Use a no-binding parent that always returns canResolve=false
        val stubParent = object : kr.acda.arccore.api.di.DependencyResolver {
            override fun <T : Any> resolve(type: KClass<T>, moduleId: String): T =
                error("Should not be called")
            override fun <T : Any> canResolve(type: KClass<T>, moduleId: String): Boolean = false
        }
        val g = GeneratedObjectGraph("myModule", stubParent)

        assertThrows<ObjectGraphException> {
            g.resolve(ServiceA::class)
        }
    }

    @Test
    fun `cleanup clears all registered types`() {
        val g = graph()
        g.register(SingletonInjectorA())
        g.resolve(ServiceA::class) // populate singleton cache

        g.cleanup()

        // After cleanup the graph is empty — even registered types are gone
        assertFalse(g.isRegistered(ServiceA::class))
        assertEquals(0, g.registeredCount())
    }

    @Test
    fun `cleanup invokes injector cleanup on singleton instances`() {
        var cleaned = false
        val injector = object : GeneratedInjector<ServiceA> {
            override val targetClass: KClass<ServiceA> = ServiceA::class
            override val scope: Scope = Scope.Singleton
            override fun create(context: InjectionContext): ServiceA = ServiceA()
            override fun cleanup(instance: ServiceA) { cleaned = true }
        }

        val g = graph()
        g.register(injector)
        g.resolve(ServiceA::class) // create the singleton

        g.cleanup()

        assertTrue(cleaned, "cleanup() must call GeneratedInjector.cleanup on cached instances")
    }

    @Test
    fun `moduleId is exposed correctly`() {
        val g = graph("economy-module")
        assertEquals("economy-module", g.moduleId)
    }
}
