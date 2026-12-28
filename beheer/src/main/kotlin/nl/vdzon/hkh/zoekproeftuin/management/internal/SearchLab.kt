package nl.vdzon.hkh.zoekproeftuin.management.internal

import nl.vdzon.hkh.zoekproeftuin.graph.GraphIndex
import nl.vdzon.hkh.zoekproeftuin.graph.TrialGraph
import nl.vdzon.hkh.zoekproeftuin.search.SearchSteps
import nl.vdzon.hkh.zoekproeftuin.search.model.*
import nl.vdzon.hkh.zoekproeftuin.source.TextIndex
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.vector.IndexLab
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import kotlin.time.TimeSource.Monotonic

/** Gebruik dezelfde weging als de zoekserver. De vraagvector komt hier uitsluitend uit de proefindex. */
@Service
@Profile("trial")
internal class SearchLab(
    private val sources: TrialSources, private val text: TextIndex, private val graph: GraphIndex,
    private val projection: TrialGraph, private val vector: IndexLab, private val search: SearchSteps
) {
    private fun rows(version: String) = when (version) {
        "active" -> graph.evidence()
        "preview" -> projection.preview(false)
        "relations" -> projection.preview(true)
        else -> error("Onbekende graph")
    }

    fun stats(version: String): Map<String, Any> {
        val ids = sources.currentIds().toSet()
        val data = rows(version).filter { it.documentId in ids }
        val connections = data.filter { it.description != null }.map { it.claimId }.distinct()
        return mapOf("documents" to ids.size, "covered" to data.distinctBy { it.documentId }.size,
            "nodes" to data.distinctBy { it.nodeId }.size, "connections" to connections.size,
            "vector" to vector.coverage())
    }

    fun test(question: String, mode: String, version: String, seeds: Int): List<Ranking> {
        val terms = search.terms(question)
        require(terms.isNotEmpty())
        val routes = mutableListOf<Ranking>()
        if (mode == "combined") {
            routes += measure("exact") { text.exact(terms).map { Hit(it.documentId,it.score,it.matches, matchedTerms = it.matchedTerms) } }
            routes += measure("fuzzy") { text.fuzzy(terms).map { Hit(it.documentId,it.score,it.matches) } }
        }
        if (mode != "vector") routes += measure("graph") { search.graphHits(rows(version),terms) }
        if (mode != "graph") routes += measure("vector") {
            val hits = if (seeds == 0) vector.cachedQuestion(question) else vector.feedback(terms,seeds)
            val origin = if (seeds == 0) "vraagvector" else "$seeds startfragment(en)"
            hits.map { Hit(it.documentId,it.score,"Cosinus · $origin",it.passage) }
        }
        val current = search.current(routes)
        val rankings = if (mode == "combined") listOf(measure("combined") { search.combine(current) }) + current else current
        return rankings.map { it.copy(hits = it.hits.take(10)) }
    }

    private fun measure(method: String, action: () -> List<Hit>): Ranking {
        val mark = Monotonic.markNow()
        val result = action()
        return Ranking(method,result,mark.elapsedNow().inWholeMilliseconds)
    }
}
