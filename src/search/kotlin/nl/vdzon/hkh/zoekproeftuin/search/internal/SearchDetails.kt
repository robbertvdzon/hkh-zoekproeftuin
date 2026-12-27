package nl.vdzon.hkh.zoekproeftuin.search.internal

import nl.vdzon.hkh.zoekproeftuin.search.model.*
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.extraction.ReadingIndex
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component

@Component
@Profile("trial")
internal class SearchDetails(private val sources: TrialSources, private val readings: ReadingIndex) {
    /** Ook een oude graph mag geen vervallen document teruggeven. */
    fun current(routes: List<Ranking>): List<Ranking> {
        val active = sources.currentIds().toSet()
        return routes.map { route ->
            val current = route.hits.filter { it.documentId in active }
            val hits = current.map { it.copy(relatedDocumentIds = it.relatedDocumentIds.filter(active::contains)) }
            val reachable = hits.filter { it.score >= 1 }.flatMap { it.relatedDocumentIds }.toSet()
            route.copy(hits = hits.filter { route.method != "graph" || it.score >= 1 || it.documentId in reachable })
        }
    }

    fun describe(routes: List<Ranking>, terms: List<String>): Map<Long, DocumentInfo> {
        val ids = routes.flatMap { it.hits }.map { it.documentId }.distinct()
        if (ids.isEmpty()) return emptyMap()
        val findings = readings.findings(ids).groupBy { it.documentId }
        // De proef bevat 250 bronnen. Lees ze per pagina om een query per treffer te vermijden.
        val documents = generateSequence(0) { it + 100 }.map { sources.search("", it) }
            .takeWhile { it.isNotEmpty() }.flatten().filter { it.id in ids }
        return documents.associate { doc ->
            val ranked = findings[doc.id].orEmpty().sortedByDescending { hit ->
                terms.count { hit.description.contains(it, ignoreCase = true) }
            }
            val (stories, claims) = ranked.partition { it.kind == "anekdote" }
            doc.id to DocumentInfo(doc.collection, doc.number, doc.title.orEmpty(),
                claims.take(3).map { "${it.description} (${it.confidence} · ${it.status})" },
                stories.take(2).map { "${it.description} (${it.status})" },
                snippet(doc.fields.values, terms), yearFields(doc.fields, terms))
        }
    }
}
