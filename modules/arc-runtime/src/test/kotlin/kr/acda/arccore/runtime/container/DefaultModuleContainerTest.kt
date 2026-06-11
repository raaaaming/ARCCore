package kr.acda.arccore.runtime.container

import kr.acda.arccore.api.exception.ModuleStateException
import kr.acda.arccore.api.module.ModuleState
import kr.acda.arccore.runtime.mockContext
import kr.acda.arccore.runtime.mockModule
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class DefaultModuleContainerTest {

    // ── 초기 상태 ──────────────────────────────────────────────────

    @Test
    fun `초기 상태는 CREATED이다`() {
        val container = DefaultModuleContainer(mockModule("test"))
        assertEquals(ModuleState.CREATED, container.state)
    }

    @Test
    fun `초기 failureCause는 null이다`() {
        val container = DefaultModuleContainer(mockModule("test"))
        assertNull(container.failureCause)
    }

    @Test
    fun `초기 context는 null이다`() {
        val container = DefaultModuleContainer(mockModule("test"))
        assertNull(container.context)
    }

    // ── 정상 상태 전이 ─────────────────────────────────────────────

    @Test
    fun `CREATED에서 LOADED로 전이 성공`() {
        val container = DefaultModuleContainer(mockModule("m"))
        assertTrue(container.transitionTo(ModuleState.LOADED))
        assertEquals(ModuleState.LOADED, container.state)
    }

    @Test
    fun `LOADED에서 ENABLING으로 전이 성공`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionTo(ModuleState.LOADED)
        assertTrue(container.transitionTo(ModuleState.ENABLING))
        assertEquals(ModuleState.ENABLING, container.state)
    }

    @Test
    fun `ENABLING에서 ENABLED로 전이 성공`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionTo(ModuleState.LOADED)
        container.transitionTo(ModuleState.ENABLING)
        assertTrue(container.transitionTo(ModuleState.ENABLED))
        assertEquals(ModuleState.ENABLED, container.state)
    }

    @Test
    fun `ENABLED에서 DISABLING으로 전이 성공`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionTo(ModuleState.LOADED)
        container.transitionTo(ModuleState.ENABLING)
        container.transitionTo(ModuleState.ENABLED)
        assertTrue(container.transitionTo(ModuleState.DISABLING))
        assertEquals(ModuleState.DISABLING, container.state)
    }

    @Test
    fun `DISABLING에서 DISABLED로 전이 성공`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionTo(ModuleState.LOADED)
        container.transitionTo(ModuleState.ENABLING)
        container.transitionTo(ModuleState.ENABLED)
        container.transitionTo(ModuleState.DISABLING)
        assertTrue(container.transitionTo(ModuleState.DISABLED))
        assertEquals(ModuleState.DISABLED, container.state)
    }

    @Test
    fun `DISABLED에서 UNLOADING으로 전이 성공`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionTo(ModuleState.LOADED)
        container.transitionTo(ModuleState.ENABLING)
        container.transitionTo(ModuleState.ENABLED)
        container.transitionTo(ModuleState.DISABLING)
        container.transitionTo(ModuleState.DISABLED)
        assertTrue(container.transitionTo(ModuleState.UNLOADING))
        assertEquals(ModuleState.UNLOADING, container.state)
    }

    @Test
    fun `UNLOADING에서 UNLOADED로 전이 성공`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionTo(ModuleState.LOADED)
        container.transitionTo(ModuleState.ENABLING)
        container.transitionTo(ModuleState.ENABLED)
        container.transitionTo(ModuleState.DISABLING)
        container.transitionTo(ModuleState.DISABLED)
        container.transitionTo(ModuleState.UNLOADING)
        assertTrue(container.transitionTo(ModuleState.UNLOADED))
        assertEquals(ModuleState.UNLOADED, container.state)
    }

    // ── 롤백 전이 ─────────────────────────────────────────────────

    @Test
    fun `ENABLING에서 LOADED로 롤백 전이 성공`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionTo(ModuleState.LOADED)
        container.transitionTo(ModuleState.ENABLING)
        assertTrue(container.transitionTo(ModuleState.LOADED))
        assertEquals(ModuleState.LOADED, container.state)
    }

    @Test
    fun `DISABLING에서 ENABLED로 롤백 전이 성공`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionTo(ModuleState.LOADED)
        container.transitionTo(ModuleState.ENABLING)
        container.transitionTo(ModuleState.ENABLED)
        container.transitionTo(ModuleState.DISABLING)
        assertTrue(container.transitionTo(ModuleState.ENABLED))
        assertEquals(ModuleState.ENABLED, container.state)
    }

    // ── 잘못된 전이 ────────────────────────────────────────────────

    @Test
    fun `CREATED에서 ENABLED로 직접 전이는 예외 발생`() {
        val container = DefaultModuleContainer(mockModule("m"))
        assertThrows(ModuleStateException::class.java) {
            container.transitionTo(ModuleState.ENABLED)
        }
        // 상태가 변경되지 않아야 함
        assertEquals(ModuleState.CREATED, container.state)
    }

    @Test
    fun `CREATED에서 DISABLING으로 전이는 예외 발생`() {
        val container = DefaultModuleContainer(mockModule("m"))
        assertThrows(ModuleStateException::class.java) {
            container.transitionTo(ModuleState.DISABLING)
        }
    }

    @Test
    fun `UNLOADED에서 어떤 상태로도 전이 불가`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionTo(ModuleState.LOADED)
        container.transitionTo(ModuleState.ENABLING)
        container.transitionTo(ModuleState.ENABLED)
        container.transitionTo(ModuleState.DISABLING)
        container.transitionTo(ModuleState.DISABLED)
        container.transitionTo(ModuleState.UNLOADING)
        container.transitionTo(ModuleState.UNLOADED)

        for (target in ModuleState.entries) {
            assertThrows(ModuleStateException::class.java) {
                container.transitionTo(target)
            }
        }
    }

    // ── FAILED 전이 및 failureCause ────────────────────────────────

    @Test
    fun `CREATED에서 FAILED 전이 시 failureCause 저장됨`() {
        val container = DefaultModuleContainer(mockModule("m"))
        val error = RuntimeException("boom")
        container.transitionToFailed(error)
        assertEquals(ModuleState.FAILED, container.state)
        assertSame(error, container.failureCause)
    }

    @Test
    fun `LOADED에서 FAILED 전이 시 failureCause 저장됨`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionTo(ModuleState.LOADED)
        val error = IllegalStateException("load failed")
        container.transitionToFailed(error)
        assertEquals(ModuleState.FAILED, container.state)
        assertSame(error, container.failureCause)
    }

    @Test
    fun `ENABLING에서 FAILED 전이 시 failureCause 저장됨`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionTo(ModuleState.LOADED)
        container.transitionTo(ModuleState.ENABLING)
        val error = RuntimeException("enable error")
        container.transitionToFailed(error)
        assertSame(error, container.failureCause)
    }

    @Test
    fun `error 없이 FAILED 전이 시 failureCause는 null`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionToFailed()
        assertEquals(ModuleState.FAILED, container.state)
        assertNull(container.failureCause)
    }

    // ── transitionToLoad 및 context 바인딩 ────────────────────────

    @Test
    fun `transitionToLoad는 LOADED 상태로 전이하고 context를 바인딩한다`() {
        val module = mockModule("m")
        val container = DefaultModuleContainer(module)
        val ctx = mockContext(module)

        val success = container.transitionToLoad(ctx)

        assertTrue(success)
        assertEquals(ModuleState.LOADED, container.state)
        assertSame(ctx, container.context)
    }

    @Test
    fun `transitionToLoad 실패 시 context는 바인딩되지 않는다`() {
        val module = mockModule("m")
        val container = DefaultModuleContainer(module)
        // LOADED → LOADING은 불가 (이미 LOADED 상태에서 다시 transitionToLoad 호출)
        container.transitionTo(ModuleState.LOADED)
        // 이미 LOADED → LOADED는 canTransitionTo false
        val ctx = mockContext(module)
        assertThrows(ModuleStateException::class.java) {
            container.transitionToLoad(ctx)
        }
    }

    // ── transitionToUnloaded 및 context 해제 ──────────────────────

    @Test
    fun `transitionToUnloaded는 UNLOADED 상태로 전이하고 context를 null로 해제한다`() {
        val module = mockModule("m")
        val container = DefaultModuleContainer(module)
        val ctx = mockContext(module)
        container.transitionToLoad(ctx)
        // LOADED → UNLOADING → UNLOADED
        container.transitionTo(ModuleState.UNLOADING)
        val success = container.transitionToUnloaded()

        assertTrue(success)
        assertEquals(ModuleState.UNLOADED, container.state)
        assertNull(container.context)
    }

    // ── isLoaded / isActive / isTerminal 헬퍼 ─────────────────────

    @Test
    fun `LOADED 상태에서 isLoaded는 true`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionTo(ModuleState.LOADED)
        assertTrue(container.isLoaded())
    }

    @Test
    fun `ENABLED 상태에서 isActive는 true`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionTo(ModuleState.LOADED)
        container.transitionTo(ModuleState.ENABLING)
        container.transitionTo(ModuleState.ENABLED)
        assertTrue(container.isActive())
    }

    @Test
    fun `CREATED 상태에서 isActive는 false`() {
        val container = DefaultModuleContainer(mockModule("m"))
        assertFalse(container.isActive())
    }

    @Test
    fun `FAILED 상태에서 isTerminal은 true`() {
        val container = DefaultModuleContainer(mockModule("m"))
        container.transitionToFailed()
        assertTrue(container.isTerminal())
    }

    @Test
    fun `UNLOADED 상태에서 isTerminal은 true`() {
        val module = mockModule("m")
        val container = DefaultModuleContainer(module)
        container.transitionToLoad(mockContext(module))
        container.transitionTo(ModuleState.UNLOADING)
        container.transitionToUnloaded()
        assertTrue(container.isTerminal())
    }

    @Test
    fun `description은 모듈의 description을 반환한다`() {
        val module = mockModule("my-module")
        val container = DefaultModuleContainer(module)
        assertEquals("my-module", container.description.id)
    }
}
