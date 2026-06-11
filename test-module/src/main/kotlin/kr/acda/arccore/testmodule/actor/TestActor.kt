package kr.acda.arccore.testmodule.actor

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

sealed class ActorMessage {
    data class Increment(val amount: Long) : ActorMessage()
    data class Reset(val reason: String) : ActorMessage()
    data object Shutdown : ActorMessage()
}

class TestActor(val actorId: String) {
    private val mailbox = LinkedBlockingQueue<ActorMessage>()
    private val running = AtomicBoolean(false)
    private val counter = AtomicLong(0)
    private val processedCount = AtomicLong(0)
    private var workerThread: Thread? = null

    fun start() {
        if (!running.compareAndSet(false, true)) return
        workerThread = Thread({
            while (running.get()) {
                val msg = mailbox.poll(50, java.util.concurrent.TimeUnit.MILLISECONDS) ?: continue
                when (msg) {
                    is ActorMessage.Increment -> {
                        counter.addAndGet(msg.amount)
                        processedCount.incrementAndGet()
                    }
                    is ActorMessage.Reset -> {
                        counter.set(0)
                        processedCount.incrementAndGet()
                    }
                    ActorMessage.Shutdown -> {
                        running.set(false)
                    }
                }
            }
        }, "TestActor-$actorId")
        workerThread?.isDaemon = true
        workerThread?.start()
    }

    fun send(msg: ActorMessage) { if (running.get()) mailbox.offer(msg) }
    fun counter(): Long = counter.get()
    fun processedCount(): Long = processedCount.get()
    fun mailboxSize(): Int = mailbox.size
    fun isRunning(): Boolean = running.get()

    fun shutdown(timeoutMs: Long = 1000L) {
        send(ActorMessage.Shutdown)
        workerThread?.join(timeoutMs)
        running.set(false)
    }
}
