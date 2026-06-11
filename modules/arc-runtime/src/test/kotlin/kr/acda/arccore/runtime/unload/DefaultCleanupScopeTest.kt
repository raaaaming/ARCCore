package kr.acda.arccore.runtime.unload

import kr.acda.arccore.loader.unload.DefaultCleanupScope
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicInteger

class DefaultCleanupScopeTest {

    // ── basic registration & close ──────────────────────────────────────────

    @Test
    fun `close invokes registered closeable`() {
        val called = AtomicInteger(0)
        val scope = DefaultCleanupScope("test")
        scope.register(AutoCloseable { called.incrementAndGet() })
        scope.close()
        assertEquals(1, called.get())
    }

    @Test
    fun `close invokes onClose lambda`() {
        val called = AtomicInteger(0)
        val scope = DefaultCleanupScope("test")
        scope.onClose { called.incrementAndGet() }
        scope.close()
        assertEquals(1, called.get())
    }

    @Test
    fun `close is idempotent`() {
        val called = AtomicInteger(0)
        val scope = DefaultCleanupScope("test")
        scope.register(AutoCloseable { called.incrementAndGet() })
        scope.close()
        scope.close()
        assertEquals(1, called.get())
    }

    @Test
    fun `isClosed returns false before close and true after`() {
        val scope = DefaultCleanupScope("test")
        assertFalse(scope.isClosed)
        scope.close()
        assertTrue(scope.isClosed)
    }

    // ── LIFO ordering ──────────────────────────────────────────────────────

    @Test
    fun `anonymous entries are closed in LIFO order`() {
        val order = mutableListOf<Int>()
        val scope = DefaultCleanupScope("test")
        scope.register(AutoCloseable { order.add(1) })
        scope.register(AutoCloseable { order.add(2) })
        scope.register(AutoCloseable { order.add(3) })
        scope.close()
        assertEquals(listOf(3, 2, 1), order)
    }

    @Test
    fun `named entries are closed in reverse registration order`() {
        val order = mutableListOf<String>()
        val scope = DefaultCleanupScope("test")
        scope.register("a", AutoCloseable { order.add("a") })
        scope.register("b", AutoCloseable { order.add("b") })
        scope.register("c", AutoCloseable { order.add("c") })
        scope.close()
        assertEquals(listOf("c", "b", "a"), order)
    }

    // ── named entries ──────────────────────────────────────────────────────

    @Test
    fun `release closes named entry immediately`() {
        val called = AtomicInteger(0)
        val scope = DefaultCleanupScope("test")
        scope.register("k", AutoCloseable { called.incrementAndGet() })
        scope.release("k")
        assertEquals(1, called.get())
    }

    @Test
    fun `released entry is not closed again on scope close`() {
        val called = AtomicInteger(0)
        val scope = DefaultCleanupScope("test")
        scope.register("k", AutoCloseable { called.incrementAndGet() })
        scope.release("k")
        scope.close()
        assertEquals(1, called.get())
    }

    @Test
    fun `re-registering same key replaces and closes old entry`() {
        val closedOld = AtomicInteger(0)
        val closedNew = AtomicInteger(0)
        val scope = DefaultCleanupScope("test")
        scope.register("k", AutoCloseable { closedOld.incrementAndGet() })
        scope.register("k", AutoCloseable { closedNew.incrementAndGet() })
        assertEquals(1, closedOld.get(), "old entry should be closed on replacement")
        scope.close()
        assertEquals(1, closedNew.get())
    }

    // ── exception isolation ────────────────────────────────────────────────

    @Test
    fun `exception in one closeable does not prevent others from closing`() {
        val called = AtomicInteger(0)
        val scope = DefaultCleanupScope("test")
        scope.register(AutoCloseable { throw RuntimeException("boom") })
        scope.register(AutoCloseable { called.incrementAndGet() })
        assertDoesNotThrow { scope.close() }
        assertEquals(1, called.get())
    }

    // ── closed scope guards ────────────────────────────────────────────────

    @Test
    fun `register after close throws`() {
        val scope = DefaultCleanupScope("test")
        scope.close()
        assertThrows(IllegalStateException::class.java) {
            scope.register(AutoCloseable {})
        }
    }

    @Test
    fun `onClose after close throws`() {
        val scope = DefaultCleanupScope("test")
        scope.close()
        assertThrows(IllegalStateException::class.java) {
            scope.onClose {}
        }
    }
}
