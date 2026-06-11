package kr.acda.arccore.testmodule.reactive

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

typealias StreamHandler<T> = (T) -> Unit
typealias ErrorHandler = (Throwable) -> Unit

class TestReactiveStream<T>(val streamId: String) {
    private val handlers = CopyOnWriteArrayList<StreamHandler<T>>()
    private val errorHandlers = CopyOnWriteArrayList<ErrorHandler>()
    private val active = AtomicBoolean(false)
    private val emittedCount = AtomicInteger(0)
    private val subscriberCount = AtomicInteger(0)

    fun subscribe(handler: StreamHandler<T>): TestSubscription {
        handlers.add(handler)
        subscriberCount.incrementAndGet()
        active.set(true)
        return TestSubscription(streamId) {
            handlers.remove(handler)
            subscriberCount.decrementAndGet()
            if (handlers.isEmpty()) active.set(false)
        }
    }

    fun emit(value: T) {
        if (!active.get()) return
        emittedCount.incrementAndGet()
        handlers.forEach { handler ->
            try { handler(value) } catch (e: Exception) {
                errorHandlers.forEach { it(e) }
            }
        }
    }

    fun onError(handler: ErrorHandler) { errorHandlers.add(handler) }
    fun isActive(): Boolean = active.get()
    fun emittedCount(): Int = emittedCount.get()
    fun subscriberCount(): Int = subscriberCount.get()
    fun close() { handlers.clear(); errorHandlers.clear(); active.set(false) }
}

class TestSubscription(val streamId: String, private val cancelFn: () -> Unit) : AutoCloseable {
    val cancelled = AtomicBoolean(false)
    fun cancel() { if (cancelled.compareAndSet(false, true)) cancelFn() }
    override fun close() = cancel()
}
