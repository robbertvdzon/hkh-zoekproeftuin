package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import nl.vdzon.hkh.zoekproeftuin.source.PublicSources
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper
import java.nio.file.Path
import kotlin.random.Random

@Service
internal class QueuePreparation(
    private val db: JdbcTemplate, private val sources: PublicSources, private val json: ObjectMapper
) {
    /** Reserveer één wachtrij in een lege proef. Selecteren kost geen tokens en start de worker niet. */
    @Transactional
    fun prepare(size: Int,interval: Int,microUsd: Long): Boolean {
        require(size>0 && interval>0 && microUsd>0)
        if (db.queryForObject("select state from ontology_run for update",String::class.java)!="DRAFT") return false
        val ids = interleave(sources.eligibleIds(previousSample()),size)
        if (ids.size!=size) return false
        db.batchUpdate("insert into ontology_queue(position,source_id) values (?,?)",
            ids.mapIndexed { i,id -> arrayOf<Any>(i+1,id) })
        db.update("update ontology_run set state='PAUSED',every_n=?,budget=?",interval,microUsd)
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
