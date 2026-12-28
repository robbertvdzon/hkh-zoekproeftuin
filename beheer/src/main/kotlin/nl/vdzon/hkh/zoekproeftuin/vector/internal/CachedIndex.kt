package nl.vdzon.hkh.zoekproeftuin.vector.internal

import nl.vdzon.hkh.zoekproeftuin.vector.IndexLab
import nl.vdzon.hkh.zoekproeftuin.vector.internal.database.*
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.vector.model.VectorHit
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper
import java.nio.file.Path

@Service
@Profile("trial")
internal class CachedIndex(
    private val sources: TrialSources, private val db: LabRepository,
    private val index: VectorRepository, private val json: ObjectMapper
) : IndexLab {
    private val folder = Path.of("prive/p43")
    private val model = "baai/bge-m3"

    override fun coverage(): Map<String, Int> {
        val ids = sources.currentIds().toSet()
        val counts = db.counts(model).filterKeys(ids::contains)
        return mapOf("documents" to ids.size, "indexed" to counts.size, "passages" to counts.values.sum())
    }

    @Transactional
    override fun restore(): Int {
        val chunks = json.readTree(folder.resolve("chunks.json").toFile()).toList()
        val cached = chunks.indices.groupBy { chunks[it][0].asLong() }
        val vectors = readVectors(chunks.size)
        val matching = generateSequence(0) { it + 100 }.map { sources.search("", it) }
            .takeWhile { it.isNotEmpty() }.flatten().filter { doc ->
                val texts = cached[doc.id]?.map { chunks[it][1].asString() }
                texts == passages(doc.fields)
            }.toList()
        check(matching.isNotEmpty())
        db.clear(model, matching.map { it.id })
        for (doc in matching) {
            index.insert(doc.id, model, passages(doc.fields), cached.getValue(doc.id).map { vectors[it] })
        }
        return matching.size
    }

    private fun readVectors(size: Int): List<List<Double>> {
        val result = mutableListOf<List<Double>>()
        while (result.size < size) {
            val file = folder.resolve("c${result.size}.json")
            val batch = json.readTree(file.toFile()).path("vectors").toList()
            require(batch.isNotEmpty())
            for (row in batch) {
                require(row.size() == 1024 && row.all { it.isNumber && it.asDouble().isFinite() })
                result.add(row.toList().map { it.asDouble() }.also { require(it.any { n -> n != 0.0 }) })
            }
        }
        check(result.size == size)
        return result
    }

    override fun cachedQuestion(question: String): List<VectorHit> {
        val questions = folder.resolve("questions").toFile().readLines()
        val position = questions.indexOfFirst { it.split('|')[1] == question }
        require(position >= 0)
        val file = folder.resolve("q$position.json").toFile()
        val vector = json.readTree(file).path("vectors").toList().single()
        require(vector.size() == 1024 && vector.all { it.isNumber && it.asDouble().isFinite() })
        return index.nearest(model, sources.currentIds(), vector.toList().map { it.asDouble() })
    }

    override fun feedback(terms: List<String>, seeds: Int): List<VectorHit> {
        require(seeds in setOf(1,3))
        val ids = sources.currentIds()
        if (ids.isEmpty() || terms.isEmpty()) return emptyList()
        val vector = db.centroid(model, ids, terms, seeds) ?: return emptyList()
        return index.nearest(model, ids, vector)
    }
}
