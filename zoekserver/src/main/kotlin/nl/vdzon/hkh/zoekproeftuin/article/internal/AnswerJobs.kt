package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.ArchiveAnswer
import nl.vdzon.hkh.zoekproeftuin.article.internal.database.SessionRepository
import nl.vdzon.hkh.zoekproeftuin.article.internal.model.Journal
import nl.vdzon.hkh.zoekproeftuin.article.model.*
import org.springframework.stereotype.Service
import org.springframework.context.event.EventListener
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.ContextClosedEvent
import org.slf4j.LoggerFactory
import java.util.UUID
import java.util.concurrent.*

@Service
internal class AnswerJobs(private val store: SessionRepository, private val service: AnswerProcessor) : ArchiveAnswer {
    private val active = mutableMapOf<UUID,Run>()
    private val workers = Executors.newFixedThreadPool(2)
    private val cleanup = Executors.newSingleThreadScheduledExecutor()
    private val log = LoggerFactory.getLogger(javaClass)
    @Volatile private var closing = false

    @EventListener(ApplicationReadyEvent::class)
    fun restart() {
        store.clean()
        store.pending().forEach { open(it, recovering = true) }
        cleanup.scheduleWithFixedDelay({ runCatching { store.clean() }.onFailure { log.warn("Sessieopruiming mislukt") } },
            1,1,TimeUnit.HOURS)
    }

    @EventListener(ContextClosedEvent::class)
    fun stop() {
        closing = true
        cleanup.shutdownNow()
        workers.shutdownNow()
    }

    override fun follow(request: Request, send: (Update) -> Unit): Boolean {
        val run = open(request) ?: return false
        run.follow(send)
        return true
    }

    @Synchronized
    private fun open(request: Request, recovering: Boolean = false): Run? {
        val id = request.id
        val previous = store.read(id,"request",Request::class.java)
        require(previous == null || previous == request)
        active[id]?.let { return it }
        if (previous != null) {
            store.read(id,"done",Journal::class.java)?.let { return Run(it.events) }
        }
        if (closing || (!recovering && active.size >= 2)) return null
        store.save(id,"request",request)
        val run = Run()
        active[id] = run
        workers.submit {
            try {
                run.publish(Update("start",true))
                try {
                    service.process(request,run::publish)
                } catch (e: Exception) {
                    log.warn("Zoekactie onderbroken type={}",e.javaClass.simpleName)
                    run.publish(Update("failed","article"))
                }
                if (!closing) {
                    val done = Update("done",true)
                    store.save(id,"done",Journal(run.events + done))
                    run.publish(done)
                }
            } finally {
                run.close()
                synchronized(this) { active.remove(id) }
            }
        }
        return run
    }

    /** De HTTP-lezer wacht alleen op het volgende bericht. Schrijven naar het netwerk
     * gebeurt buiten het slot, zodat ook een trage browser het onderzoek niet ophoudt. */
    private class Run(initial: List<Update> = emptyList()) {
        val events = initial.toMutableList()
        private val monitor = Object()
        private var closed = initial.isNotEmpty()

        fun publish(update: Update) = synchronized(monitor) {
            events.add(update)
            monitor.notifyAll()
        }
        fun close() = synchronized(monitor) {
            closed = true
            monitor.notifyAll()
        }
        fun follow(send: (Update) -> Unit) {
            var index = 0
            while (true) {
                val event = synchronized(monitor) {
                    while (index == events.size && !closed) monitor.wait()
                    events.getOrNull(index++) ?: return
                }
                send(event)
            }
        }
    }
}
