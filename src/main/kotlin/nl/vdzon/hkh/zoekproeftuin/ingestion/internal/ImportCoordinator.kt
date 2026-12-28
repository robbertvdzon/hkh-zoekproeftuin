package nl.vdzon.hkh.zoekproeftuin.ingestion.internal

import nl.vdzon.hkh.zoekproeftuin.extraction.DocumentExtraction
import nl.vdzon.hkh.zoekproeftuin.ingestion.ImportJobs
import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.database.JobRepository
import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model.CollectionStatus
import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model.Progress
import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model.Batch
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceImported
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.context.annotation.Profile
import org.springframework.context.event.ContextClosedEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Service
import org.springframework.transaction.event.TransactionalEventListener
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

@Service
@Profile("trial")
internal class ImportCoordinator(
    private val sources: TrialSources,
    private val reader: DocumentExtraction,
    private val jobs: JobRepository
) : ImportJobs {
    private val log = LoggerFactory.getLogger(javaClass)
    private val collections = listOf("archief", "artikelen", "beeldbank", "bidprent", "library", "objecten", "transcripties")
    private val processor = JobProcessor(sources, reader, jobs)
    private val failed = AtomicInteger()
    @Volatile private var coordinator: Thread? = null
    @Volatile private var closing = false
    @Volatile private var pause = false
    @Volatile private var issue: String? = null
    @Volatile private var dirty = true

    @TransactionalEventListener
    fun invalidate(event: SourceImported) { dirty = true }

    override fun search(documentId: Long) = jobs.status(documentId)

    private fun synchronizeJobs(): Map<String, List<Long>> {
        dirty = false
        try {
            val current = collections.associateWith(sources::current)
            jobs.reconcile(current, reader.completed())
            return current
        } catch (error: Exception) {
            dirty = true
            throw error
        }
    }

    @Synchronized
    fun progress(): Progress {
        if (dirty && coordinator == null) jobs.lock().use { synchronizeJobs() }
        val counts = jobs.counts()
        val byCollection = collections.associateWith { counts[it] ?: CollectionStatus(0, 0) }
        val count = byCollection.values.sumOf { it.processed }
        val total = byCollection.values.sumOf { it.total }
        val state = when {
            coordinator != null -> "RUNNING"
            issue != null -> "ERROR"
            total > 0 && total == count -> "DONE"
            pause -> "PAUSED"
            else -> "IDLE"
        }
        return Progress(state, count, total, failed.get(), byCollection, issue)
    }

    @Synchronized
    fun readOne(id: Long, method: String): Map<String, String> {
        require(method in setOf("Codex", "OpenAI"))
        check(coordinator == null && !closing)
        return jobs.lock().use {
            synchronizeJobs()
            requireNotNull(sources.findCurrent(id))
            if (jobs.status(id) == "DONE") return mapOf("status" to "Al verwerkt")
            pause = false
            val error = try {
                processor.process(id, method, manual = true) { pause }
            } finally {
                dirty = true
            }
            issue = error
            if (error == null) mapOf("status" to "Verwerkt") else mapOf("error" to error)
        }
    }

    /** Beslis en start onder hetzelfde slot. */
    @Synchronized
    fun advance(selection: List<String>, readers: Int, room: Int, retried: Boolean): Batch {
        val batch = ArchivePlan.next(progress(), selection, readers, room, retried)
        if (batch.limit > 0) start(batch.limit, readers, batch.collection)
        return batch
    }

    @Synchronized
    fun start(limit: Int? = null, readers: Int = 7, collection: String? = null): Progress {
        require(collection == null || collection in collections)
        require(readers == 7 || readers == 14)
        require(limit == null || limit > 0)
        check(!closing)
        if (coordinator != null) return progress()

        val lock = jobs.lock()
        try {
            val current = synchronizeJobs()
            val open = jobs.pending()
            val selected = if (collection == null) collections else listOf(collection)
            val queue = ReadingQueue(selected.map { current.getValue(it).filter(open::contains) }, limit)
            failed.set(0)
            pause = false
            issue = null
            launch(queue, readers, selected.size, lock)
        } catch (error: Exception) {
            coordinator = null
            lock.close()
            throw error
        }
        return progress()
    }

    private fun launch(queue: ReadingQueue, readers: Int, size: Int, lock: AutoCloseable) {
        val trace = MDC.get("queryId")
        val thread = Thread.ofVirtual().unstarted {
            try {
                lock.use { runGroup(queue, readers, size, trace) }
            } finally {
                coordinator = null
            }
        }
        coordinator = thread
        thread.start()
    }

    private fun runGroup(queue: ReadingQueue, readers: Int, size: Int, trace: String?) {
        log.info("stap=lezers_starten aantal={}", readers)
        Executors.newVirtualThreadPerTaskExecutor().use { executor ->
            repeat(readers) { index ->
                executor.execute {
                    MDC.putCloseable("queryId", trace).use { consume(queue, index % size) }
                }
            }
        }
        if (queue.reachedLimit()) pause = true
    }

    private fun consume(queue: ReadingQueue, preferred: Int) {
        while (!pause) {
            val id = queue.next(preferred) ?: return
            try {
                val error = processor.process(id, "Codex", manual = false) { pause } ?: continue
                failed.incrementAndGet()
                recordFailure(error)
            } catch (error: Exception) {
                failed.incrementAndGet()
                issue = error.javaClass.simpleName
                log.warn("stap=lezen fout={}", issue)
                dirty = true
                pause = true
            }
        }
    }

    @Synchronized
    private fun recordFailure(error: String) {
        if (pause) return
        issue = error
        if (error.startsWith("Codex")) pause = true
    }

    @Synchronized
    fun requestPause(): Progress {
        pause = true
        return progress()
    }

    @EventListener(ContextClosedEvent::class)
    fun shutdown() {
        closing = true
        pause = true
        coordinator?.let {
            it.interrupt()
            it.join(15_000)
        }
    }
}
