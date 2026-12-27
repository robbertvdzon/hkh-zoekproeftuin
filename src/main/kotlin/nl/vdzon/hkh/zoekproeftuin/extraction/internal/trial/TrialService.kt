package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.extraction.TrialFacts
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.TrialRepository
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import org.springframework.context.event.ContextClosedEvent
import org.springframework.context.event.EventListener
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

@Service
@Profile("trial")
internal class TrialService(
    private val sources: TrialSources, private val db: TrialRepository, private val reader: DocumentReader
): TrialFacts, nl.vdzon.hkh.zoekproeftuin.extraction.ReadingIndex {
    override fun findings(ids: List<Long>) = db.search("", ids, Int.MAX_VALUE)
    private val log = LoggerFactory.getLogger(javaClass)
    private val collections = listOf("archief","artikelen","beeldbank","bidprent","library","objecten","transcripties")
    @Volatile private var coordinator: Thread? = null
    @Volatile private var closing = false
    private val running get() = coordinator != null
    @Volatile private var pause = false
    @Volatile private var issue: String? = null
    private val failed = AtomicInteger()

    fun flag(claimId: Long, reason: String): Boolean {
        require(reason.isNotBlank() && reason.length <= 500)
        val changed = db.flag(claimId, reason.trim())
        log.info("stap=bewering_markeren gewijzigd={}", changed)
        return changed
    }

    fun document(id: Long) = requireNotNull(sources.find(id))
    fun findings(id: Long) = db.search("", listOf(id), Int.MAX_VALUE)

    override fun search(query: String) = db.search(query, sources.currentIds())
    override fun graphInput() = db.graph(sources.currentIds().toSet())

    fun completed() = db.completed()

    @Synchronized
    fun readOne(id: Long, method: String): Map<String, String> {
        check(!running && !closing)
        val current = requireNotNull(sources.findCurrent(id))
        if (id in db.completed()) return mapOf("status" to "Al verwerkt")
        val error = reader.read(current, method)
        return if (error == null) mapOf("status" to "Verwerkt") else mapOf("error" to error)
    }

    fun progress(): Progress {
        // Een momentopname tijdens de laatste schrijftransactie mag nog RUNNING tonen.
        val busy = running
        val done = db.completed()
        val byCollection = collections.associateWith {
            val ids = sources.current(it)
            CollectionStatus(ids.count(done::contains), ids.size)
        }
        val count = byCollection.values.sumOf { it.processed }
        val total = byCollection.values.sumOf { it.total }
        val state = when {
            busy || running -> "RUNNING"
            pause -> "PAUSED"
            issue != null -> "ERROR"
            total > 0 && total == count -> "DONE"
            else -> "IDLE"
        }
        return Progress(state,count,total,failed.get(),byCollection,issue)
    }

    @Synchronized
    fun start(limit: Int? = null, readers: Int = 7, collection: String? = null): Progress {
        require(collection == null || collection in collections)
        require(readers == collections.size || readers == 2 * collections.size)
        check(!closing)
        if (running) return progress()
        val done = db.completed()
        val selected = collection?.let { listOf(it) } ?: collections
        val pending = ReadingQueue(selected.map { sources.current(it).filterNot(done::contains) }, limit)
        failed.set(0)
        issue = null
        pause = false
        val trace = MDC.get("queryId")
        coordinator = Thread.ofVirtual().unstarted {
            try {
                Executors.newVirtualThreadPerTaskExecutor().use { executor ->
                    log.info("stap=lezers_starten aantal={} limiet={}", readers, limit)
                    repeat(readers) { worker ->
                        val preferred = worker % selected.size
                        executor.execute { MDC.putCloseable("queryId", trace).use { process(pending, preferred) } }
                    }
                }
            } finally {
                if (pending.reachedLimit()) pause = true
                coordinator = null
            }
        }
        coordinator!!.start()
        return progress()
    }

    private fun process(queue: ReadingQueue, preferred: Int) {
        while (!pause) {
            val id = queue.next(preferred) ?: return
            try {
                // Een latere import kan deze versie inmiddels hebben vervangen of afgeschermd.
                val current = sources.findCurrent(id) ?: continue
                val error = if (isLongOcr(current)) reader.readLong(current) { pause } else reader.read(current)
                if (error == null) continue
                failed.incrementAndGet()
                issue = error
                if (error.startsWith("Codex")) pause = true
            } catch (e: Exception) {
                failed.incrementAndGet()
                log.warn("stap=lezen fout={}",e.javaClass.simpleName)
                issue = e.javaClass.simpleName
                pause = true
            }
        }
    }

    /** Stop de CLI-processen vóór het sluiten van de datasource. Een volgende start
     * bouwt de wachtrij opnieuw op uit de actuele documenten zonder gekozen lezing. */
    @EventListener(ContextClosedEvent::class)
    @Synchronized
    fun shutdown() {
        closing = true
        pause = true
        val thread = coordinator ?: return
        thread.interrupt()
        thread.join(15_000)
    }

    @Synchronized
    fun requestPause(): Progress {
        if (running) pause = true
        return progress()
    }
}
