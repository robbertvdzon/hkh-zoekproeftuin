package nl.vdzon.hkh.zoekproeftuin.search.internal

import nl.vdzon.hkh.zoekproeftuin.search.Search
import nl.vdzon.hkh.zoekproeftuin.search.model.*
import nl.vdzon.hkh.zoekproeftuin.source.TextIndex
import nl.vdzon.hkh.zoekproeftuin.graph.GraphIndex
import nl.vdzon.hkh.zoekproeftuin.vector.VectorIndex
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import java.util.concurrent.Executors
import kotlin.time.TimeSource.Monotonic

@Service
@Profile("trial")
internal class SearchService(
    private val text: TextIndex,
    private val graph: GraphIndex,
    private val vector: VectorIndex,
    private val details: SearchDetails
) : Search, nl.vdzon.hkh.zoekproeftuin.search.SearchSteps {
    override fun terms(question: String) = words(question)
    override fun graphHits(rows: List<nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence>, terms: List<String>) =
        rankGraph(rows, terms)
    override fun current(routes: List<Ranking>) = details.current(routes)
    override fun combine(routes: List<Ranking>) = fuse(routes)

    private val log = LoggerFactory.getLogger(javaClass)

    override fun search(query: SearchQuery): SearchResult {
        val start = Monotonic.markNow()
        val terms = words(query.text)
        require(query.text.length in 1..200 && terms.isNotEmpty())
        val routes = parallelSearch(query.text, terms)
        val rankings = details.current(routes)
        val combined = measure("combined") { fuse(rankings) }
        val selected = shortlist(combined, rankings, terms.size)
        log.info("stap=selectie kandidaten={} gekozen={}", combined.hits.take(10).size, selected?.size)
        val documents = details.describe(rankings, terms)
        return SearchResult(terms, listOf(combined) + rankings, documents, start.elapsedNow().inWholeMilliseconds, selected)
    }

    private fun parallelSearch(query: String, terms: List<String>): List<Ranking> {
        val trace = MDC.get("queryId")
        val routes = linkedMapOf(
            "exact" to { text.exact(terms).map { Hit(it.documentId, it.score, "Exact · " + it.matches) } },
            "fuzzy" to { text.fuzzy(terms).map { Hit(it.documentId, it.score, "Lijkt op · " + it.matches) } },
            "graph" to { rankGraph(graph.evidence(), terms) },
            "vector" to { semantic(query) }
        )
        return Executors.newVirtualThreadPerTaskExecutor().use { executor ->
            routes.map { (name, action) ->
                executor.submit<Ranking> {
                    if (trace != null) MDC.put("queryId", trace)
                    measure(name, action)
                }
            }.map { it.get() }
        }
    }

    private fun semantic(query: String): List<Hit> {
        val state = vector.status()
        check(state.indexed == state.documents) { "Onvolledige vectorindex" }
        return vector.search(query).map { Hit(it.documentId, it.score, "Beste passage · cosinus", it.passage) }
    }

    private fun measure(name: String, action: () -> List<Hit>): Ranking {
        val start = Monotonic.markNow()
        val hits = try {
            action()
        } catch (error: Exception) {
            log.warn("stap=zoeken route={} fout={}", name, error.javaClass.simpleName)
            return Ranking(name, emptyList(), start.elapsedNow().inWholeMilliseconds, "Route niet beschikbaar")
        }
        val ms = start.elapsedNow().inWholeMilliseconds
        log.info("stap=zoeken route={} treffers={} duurMs={}", name, hits.size, ms)
        return Ranking(name, hits, ms)
    }
}
