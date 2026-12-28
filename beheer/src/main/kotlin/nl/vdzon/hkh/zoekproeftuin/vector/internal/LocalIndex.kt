package nl.vdzon.hkh.zoekproeftuin.vector.internal

import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.vector.VectorIndex
import nl.vdzon.hkh.zoekproeftuin.vector.internal.database.VectorRepository
import nl.vdzon.hkh.zoekproeftuin.vector.model.*
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import org.slf4j.LoggerFactory
import java.util.concurrent.atomic.AtomicBoolean

@Service
@Profile("trial")
internal class LocalIndex(
    private val sources: TrialSources,
    private val store: VectorRepository,
    private val encoder: RouterEncoder
) : VectorIndex {
    private val running = AtomicBoolean()
    private val log = LoggerFactory.getLogger(javaClass)

    override fun status(): IndexState {
        val current = sources.currentIds()
        val ready = store.indexed(encoder.model)
        return IndexState(current.size, current.count(ready::contains), encoder.model, running.get())
    }

    override fun build(): IndexState {
        if (!running.compareAndSet(false,true)) return status()
        try {
            val pending = sources.currentIds() - store.indexed(encoder.model)
            pending.forEachIndexed { index, id ->
                val doc = requireNotNull(sources.findCurrent(id))
                val chunks = passages(doc.fields)
                val vectors = chunks.chunked(12).flatMap { encoder.encode(it) }
                store.insert(id, encoder.model, chunks, vectors)
                log.info("stap=indexeren positie={} totaal={} fragmenten={}", index+1, pending.size, chunks.size)
            }
        } finally {
            running.set(false)
        }
        return status()
    }

    override fun searchWithCost(query: String, cost: (java.math.BigDecimal?) -> Unit): List<VectorHit> {
        val current = sources.currentIds()
        if (current.isEmpty() || encoder.model.isBlank() || !store.indexed(encoder.model).containsAll(current)) return emptyList()
        return store.nearest(encoder.model, current, encoder.encode(listOf(query),cost).single())
    }

    override fun search(query: String) = searchWithCost(query) {}
}
