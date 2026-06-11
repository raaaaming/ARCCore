package kr.acda.arccore.runtime.lifecycle

import kr.acda.arccore.api.lifecycle.LifecycleEvent
import kr.acda.arccore.api.lifecycle.LifecycleEventType
import kr.acda.arccore.api.lifecycle.LifecycleObserver
import kr.acda.arccore.api.module.ModuleState
import kr.acda.arccore.runtime.container.DefaultModuleContainer
import kr.acda.arccore.runtime.mockModule
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class LifecycleEventBusTest {

    private fun makeEvent(moduleId: String = "test"): LifecycleEvent {
        val container = DefaultModuleContainer(mockModule(moduleId))
        return LifecycleEvent(
            container = container,
            type = LifecycleEventType.ENABLED,
            previousState = ModuleState.ENABLING,
            currentState = ModuleState.ENABLED
        )
    }

    // ── 기본 등록/발행 ────────────────────────────────────────────

    @Test
    fun `등록된 옵저버가 이벤트를 수신한다`() {
        val bus = LifecycleEventBus()
        val received = mutableListOf<LifecycleEvent>()
        bus.addObserver { event -> received.add(event) }

        val event = makeEvent()
        bus.publish(event)

        assertEquals(1, received.size)
        assertSame(event, received[0])
    }

    @Test
    fun `여러 옵저버가 동일한 이벤트를 모두 수신한다`() {
        val bus = LifecycleEventBus()
        val count = AtomicInteger(0)

        // 서로 다른 인스턴스임을 보장하기 위해 명시적으로 5개 생성
        val observers = (1..5).map { LifecycleObserver { count.incrementAndGet() } }
        observers.forEach { bus.addObserver(it) }

        bus.publish(makeEvent())
        assertEquals(5, count.get())
    }

    @Test
    fun `옵저버가 없을 때 publish는 예외 없이 동작한다`() {
        val bus = LifecycleEventBus()
        assertDoesNotThrow { bus.publish(makeEvent()) }
    }

    // ── 예외 격리 ─────────────────────────────────────────────────

    @Test
    fun `한 옵저버가 예외를 던져도 다른 옵저버는 계속 실행된다`() {
        val bus = LifecycleEventBus()
        val log = mutableListOf<String>()

        bus.addObserver { log.add("first") }
        bus.addObserver { throw RuntimeException("intentional failure") }
        bus.addObserver { log.add("third") }

        assertDoesNotThrow { bus.publish(makeEvent()) }
        assertEquals(listOf("first", "third"), log)
    }

    @Test
    fun `모든 옵저버가 예외를 던져도 publish가 완료된다`() {
        val bus = LifecycleEventBus()
        val observers = (0..2).map { i -> LifecycleObserver { throw RuntimeException("error $i") } }
        observers.forEach { bus.addObserver(it) }
        assertDoesNotThrow { bus.publish(makeEvent()) }
    }

    // ── 중복 등록 방지 ────────────────────────────────────────────

    @Test
    fun `같은 옵저버 인스턴스를 중복 등록하면 한 번만 등록된다`() {
        val bus = LifecycleEventBus()
        val count = AtomicInteger(0)
        val observer = LifecycleObserver { count.incrementAndGet() }

        bus.addObserver(observer)
        bus.addObserver(observer)
        bus.addObserver(observer)

        bus.publish(makeEvent())
        assertEquals(1, count.get())
    }

    @Test
    fun `중복 등록 후 observerCount는 1이다`() {
        val bus = LifecycleEventBus()
        val observer = LifecycleObserver { }

        bus.addObserver(observer)
        bus.addObserver(observer)

        assertEquals(1, bus.observerCount())
    }

    // ── removeObserver ────────────────────────────────────────────

    @Test
    fun `removeObserver 후 해당 옵저버는 이벤트를 수신하지 않는다`() {
        val bus = LifecycleEventBus()
        val count = AtomicInteger(0)
        val observer = LifecycleObserver { count.incrementAndGet() }

        bus.addObserver(observer)
        bus.publish(makeEvent())
        assertEquals(1, count.get())

        bus.removeObserver(observer)
        bus.publish(makeEvent())
        // 두 번째 이벤트는 수신되지 않아야 함
        assertEquals(1, count.get())
    }

    @Test
    fun `removeObserver 후 observerCount가 줄어든다`() {
        val bus = LifecycleEventBus()
        val observer = LifecycleObserver { }

        bus.addObserver(observer)
        assertEquals(1, bus.observerCount())

        bus.removeObserver(observer)
        assertEquals(0, bus.observerCount())
    }

    @Test
    fun `등록되지 않은 옵저버를 remove해도 예외가 발생하지 않는다`() {
        val bus = LifecycleEventBus()
        val observer = LifecycleObserver { }
        assertDoesNotThrow { bus.removeObserver(observer) }
    }

    // ── observerCount ─────────────────────────────────────────────

    @Test
    fun `초기 observerCount는 0이다`() {
        val bus = LifecycleEventBus()
        assertEquals(0, bus.observerCount())
    }

    @Test
    fun `옵저버를 추가할수록 observerCount가 증가한다`() {
        val bus = LifecycleEventBus()
        // 서로 다른 인스턴스임을 보장하기 위해 명시적 익명 객체 사용
        val o1 = LifecycleObserver { }
        val o2 = LifecycleObserver { }
        val o3 = LifecycleObserver { }
        bus.addObserver(o1)
        bus.addObserver(o2)
        bus.addObserver(o3)
        assertEquals(3, bus.observerCount())
    }

    // ── 이벤트 타입별 수신 ────────────────────────────────────────

    @Test
    fun `다양한 이벤트 타입을 올바르게 전달한다`() {
        val bus = LifecycleEventBus()
        val receivedTypes = mutableListOf<LifecycleEventType>()
        bus.addObserver { event -> receivedTypes.add(event.type) }

        val container = DefaultModuleContainer(mockModule("m"))
        val events = listOf(
            LifecycleEventType.LOADED,
            LifecycleEventType.ENABLED,
            LifecycleEventType.DISABLED,
            LifecycleEventType.UNLOADED,
            LifecycleEventType.FAILED,
            LifecycleEventType.DEPENDENCY_FAILED
        )

        events.forEach { type ->
            bus.publish(
                LifecycleEvent(
                    container = container,
                    type = type,
                    previousState = ModuleState.CREATED,
                    currentState = ModuleState.CREATED
                )
            )
        }

        assertEquals(events, receivedTypes)
    }

    // ── 동시성: 이벤트 디스패치 중 옵저버 추가 ──────────────────

    @Test
    fun `이벤트 디스패치 중 옵저버 추가가 ConcurrentModificationException 없이 동작한다`() {
        val bus = LifecycleEventBus()

        // 이벤트 수신 시 자기 자신을 추가로 등록하는 옵저버
        bus.addObserver {
            bus.addObserver { /* late observer */ }
        }

        assertDoesNotThrow { bus.publish(makeEvent()) }
    }

    @Test
    fun `여러 스레드에서 동시에 publish해도 모든 옵저버가 호출된다`() {
        val bus = LifecycleEventBus()
        val callCount = AtomicInteger(0)
        val observerCount = 5
        val threadCount = 10

        // 서로 다른 인스턴스 보장
        val observers = (1..observerCount).map { LifecycleObserver { callCount.incrementAndGet() } }
        observers.forEach { bus.addObserver(it) }

        val executor = Executors.newFixedThreadPool(threadCount)
        val latch = CountDownLatch(threadCount)
        val event = makeEvent()

        repeat(threadCount) {
            executor.submit {
                bus.publish(event)
                latch.countDown()
            }
        }

        assertTrue(latch.await(5, TimeUnit.SECONDS))
        executor.shutdown()
        // 각 스레드가 observerCount번씩 호출
        assertEquals(observerCount * threadCount, callCount.get())
    }
}
