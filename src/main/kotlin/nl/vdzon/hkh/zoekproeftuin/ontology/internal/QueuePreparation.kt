package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import java.nio.file.Path
import kotlin.random.Random
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.RunRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.QueuePlan
import nl.vdzon.hkh.zoekproeftuin.source.PublicSources
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper

@Service
internal class QueuePreparation(
    private val runs: RunRepository, private val sources: PublicSources, private val json: ObjectMapper
) {
    /** Reserveer één wachtrij in een lege proef. Selecteren kost geen tokens en start de worker niet. */
    @Transactional
    fun prepare(
        size: Int, interval: Int, microUsd: Long, replayIds: List<String>?, separateFields: Boolean,
        collectionRules: Boolean, flatList: Boolean = false, batchReview: Boolean = false
    ): Boolean {
        require(size>0 && interval>0 && microUsd>0)
        if (batchReview && (!collectionRules || !flatList || interval != size)) return false
        if (runs.lockState() != "DRAFT") return false
        val split = separateFields || collectionRules
        val ids = replayIds ?: interleave(sources.eligibleIds(previousSample()), size)
        if (replayIds != null) {
            if (ids.distinct().size != size) return false
            if (ids.any { sources.findPublicText(it, split) == null }) return false
        }
        if (ids.size!=size) return false
        runs.prepare(QueuePlan(ids, interval, microUsd, split, collectionRules, flatList, batchReview))
        LoggerFactory.getLogger(javaClass).info("stap=ingepland aantal={} interval={} microUsd={}",size,interval,microUsd)
        return true
    }

    private fun previousSample(): Set<String> {
        val sample = Path.of("prive/o4/sample.json").toFile()
        val batches = json.readTree(sample).path("batches")
        val ids = mutableSetOf<String>()
        for (batch in batches) for (row in batch) ids.add(row.path(0).asString())
        check(ids.size==350 && ids.none { it.isBlank() })
        return ids
    }
}

/** Vaste loting per collectie. Door af te wisselen krijgen kleine collecties evenveel ruimte. */
internal fun interleave(groups: Map<String,List<String>>,size: Int): List<String> {
    val rng = Random(72026)
    val queues = groups.toSortedMap().values.map { it.shuffled(rng).iterator() }
    val result = mutableListOf<String>()
    while (result.size<size && queues.any { it.hasNext() }) {
        for (queue in queues) {
            if (queue.hasNext() && result.size<size) result.add(queue.next())
        }
    }
    return result
}
