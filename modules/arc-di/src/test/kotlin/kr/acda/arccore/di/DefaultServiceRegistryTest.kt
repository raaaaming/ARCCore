package kr.acda.arccore.di

import kr.acda.arccore.api.module.ArcModuleAPI
import kr.acda.arccore.api.module.ModuleContainerView
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleDescription
import kr.acda.arccore.api.module.ModuleState
import kr.acda.arccore.api.module.description.version.ModuleVersion
import kr.acda.arccore.api.service.exception.DuplicateServiceException
import kr.acda.arccore.api.service.exception.ServiceNotFoundException
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

interface EconomyService { fun balance(): Long }
interface ChatService { fun broadcast(message: String) }
class EconomyServiceImpl : EconomyService { override fun balance() = 1000L }
class ChatServiceImpl : ChatService { override fun broadcast(message: String) {} }

fun mockOwner(id: String): ModuleContainerView = object : ModuleContainerView {
    override val module = object : ArcModuleAPI {
        override val id = id
        override val description = ModuleDescription(
	        id = id,
	        name = id,
	        version = ModuleVersion(1, 0, 0),
	        description = "",
	        authors = emptyList(),
	        dependencies = emptyList(),
	        softDependencies = emptyList(),
	        loadBefore = emptyList(),
	        mainClass = "",
	        apiVersion = "1.0",
	        website = "",
	        dependPlugins = listOf(""),
	        libraries = listOf("")
        )
        override fun onLoad(context: ModuleContext) {}
        override fun onEnable() {}
        override fun onDisable() {}
        override fun onUnload() {}
    }
    override val state = ModuleState.ENABLED
    override val failureCause: Throwable? = null
    override val context: ModuleContext? = null
}

class DefaultServiceRegistryTest {

    private lateinit var registry: DefaultServiceRegistry
    private lateinit var ownerA: ModuleContainerView
    private lateinit var ownerB: ModuleContainerView

    @BeforeEach
    fun setUp() {
        registry = DefaultServiceRegistry()
        ownerA = mockOwner("module-a")
        ownerB = mockOwner("module-b")
    }

    // ── register & get ─────────────────────────────────────────────

    @Test
    fun `register and get service returns implementation`() {
        val impl = EconomyServiceImpl()
        registry.register(EconomyService::class, impl, ownerA)
        assertEquals(impl, registry.get(EconomyService::class))
    }

    @Test
    fun `get unregistered service returns null`() {
        assertNull(registry.get(EconomyService::class))
    }

    @Test
    fun `require registered service returns implementation`() {
        val impl = EconomyServiceImpl()
        registry.register(EconomyService::class, impl, ownerA)
        assertEquals(impl, registry.require(EconomyService::class))
    }

    @Test
    fun `require unregistered service throws ServiceNotFoundException`() {
        assertThrows<ServiceNotFoundException> {
            registry.require(EconomyService::class)
        }
    }

    // ── duplicate registration ─────────────────────────────────────

    @Test
    fun `duplicate registration without override throws DuplicateServiceException`() {
        registry.register(EconomyService::class, EconomyServiceImpl(), ownerA)
        assertThrows<DuplicateServiceException> {
            registry.register(EconomyService::class, EconomyServiceImpl(), ownerA)
        }
    }

    @Test
    fun `duplicate registration with override replaces service`() {
        val first = EconomyServiceImpl()
        val second = EconomyServiceImpl()
        registry.register(EconomyService::class, first, ownerA)
        registry.register(EconomyService::class, second, ownerA, override = true)
        assertEquals(second, registry.get(EconomyService::class))
    }

    @Test
    fun `override with different owner updates owner`() {
        registry.register(EconomyService::class, EconomyServiceImpl(), ownerA)
        registry.register(EconomyService::class, EconomyServiceImpl(), ownerB, override = true)
        val types = registry.registeredBy(ownerB)
        assertTrue(EconomyService::class in types)
        assertTrue(registry.registeredBy(ownerA).isEmpty())
    }

    // ── unregister ─────────────────────────────────────────────────

    @Test
    fun `unregister removes service`() {
        registry.register(EconomyService::class, EconomyServiceImpl(), ownerA)
        registry.unregister(EconomyService::class)
        assertFalse(registry.isRegistered(EconomyService::class))
    }

    @Test
    fun `unregister non-existent service does not throw`() {
        assertDoesNotThrow { registry.unregister(EconomyService::class) }
    }

    @Test
    fun `after unregister get returns null`() {
        registry.register(EconomyService::class, EconomyServiceImpl(), ownerA)
        registry.unregister(EconomyService::class)
        assertNull(registry.get(EconomyService::class))
    }

    // ── unregisterAll ──────────────────────────────────────────────

    @Test
    fun `unregisterAll removes all services owned by module`() {
        registry.register(EconomyService::class, EconomyServiceImpl(), ownerA)
        registry.register(ChatService::class, ChatServiceImpl(), ownerA)
        registry.unregisterAll(ownerA)
        assertFalse(registry.isRegistered(EconomyService::class))
        assertFalse(registry.isRegistered(ChatService::class))
    }

    @Test
    fun `unregisterAll does not remove services from other modules`() {
        registry.register(EconomyService::class, EconomyServiceImpl(), ownerA)
        registry.register(ChatService::class, ChatServiceImpl(), ownerB)
        registry.unregisterAll(ownerA)
        assertTrue(registry.isRegistered(ChatService::class))
    }

    @Test
    fun `unregisterAll returns count of removed services`() {
        registry.register(EconomyService::class, EconomyServiceImpl(), ownerA)
        registry.register(ChatService::class, ChatServiceImpl(), ownerA)
        val count = registry.unregisterAll(ownerA)
        assertEquals(2, count)
    }

    @Test
    fun `unregisterAll on module with no services returns 0`() {
        assertEquals(0, registry.unregisterAll(ownerA))
    }

    // ── ownership ──────────────────────────────────────────────────

    @Test
    fun `registeredBy returns types owned by module`() {
        registry.register(EconomyService::class, EconomyServiceImpl(), ownerA)
        registry.register(ChatService::class, ChatServiceImpl(), ownerB)
        val types = registry.registeredBy(ownerA)
        assertEquals(setOf(EconomyService::class), types)
    }

    @Test
    fun `registeredBy returns empty for module with no registrations`() {
        registry.register(EconomyService::class, EconomyServiceImpl(), ownerA)
        assertTrue(registry.registeredBy(ownerB).isEmpty())
    }

    // ── isRegistered & registeredTypes ────────────────────────────

    @Test
    fun `isRegistered returns true after registration`() {
        registry.register(EconomyService::class, EconomyServiceImpl(), ownerA)
        assertTrue(registry.isRegistered(EconomyService::class))
    }

    @Test
    fun `isRegistered returns false after unregister`() {
        registry.register(EconomyService::class, EconomyServiceImpl(), ownerA)
        registry.unregister(EconomyService::class)
        assertFalse(registry.isRegistered(EconomyService::class))
    }

    @Test
    fun `registeredTypes returns all registered types`() {
        registry.register(EconomyService::class, EconomyServiceImpl(), ownerA)
        registry.register(ChatService::class, ChatServiceImpl(), ownerB)
        assertEquals(setOf(EconomyService::class, ChatService::class), registry.registeredTypes())
    }

    @Test
    fun `registeredTypes returns empty when nothing registered`() {
        assertTrue(registry.registeredTypes().isEmpty())
    }

    // ── concurrent safety ─────────────────────────────────────────

    @Test
    fun `multiple services of different types registered and retrieved correctly`() {
        val economy = EconomyServiceImpl()
        val chat = ChatServiceImpl()
        registry.register(EconomyService::class, economy, ownerA)
        registry.register(ChatService::class, chat, ownerB)
        assertEquals(economy, registry.get(EconomyService::class))
        assertEquals(chat, registry.get(ChatService::class))
        assertEquals(2, registry.registeredTypes().size)
    }
}
