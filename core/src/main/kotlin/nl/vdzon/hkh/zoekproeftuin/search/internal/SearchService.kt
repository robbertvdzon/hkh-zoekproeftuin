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
    private val details: SearchDetails,
    private val facts: nl.vdzon.hkh.zoekproeftuin.extraction.FactTexts,
    private val compact: nl.vdzon.hkh.zoekproeftuin.summary.CompactTexts,
    @org.springframework.beans.factory.annotation.Value("\${hkh.search.variant:E}") private val variant: String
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
        var cost: java.math.BigDecimal? = java.math.BigDecimal.ZERO
        val routes = parallelSearch(query.text, terms) { cost = it }
        val rankings = details.current(routes).map(::experimentLimit)
        val combined = measure("combined") { fuse(rankings) }.let(::experimentLimit)
        val selected = shortlist(combined, rankings, terms.size)
        log.info("stap=selectie kandidaten={} gekozen={}", combined.hits.take(10).size, selected?.size)
        val documents = details.describe(rankings, terms)
        return SearchResult(terms, listOf(combined) + rankings, documents, start.elapsedNow().inWholeMilliseconds,
            selected, if (routes.any { it.method=="vector" && it.issue!=null }) null else cost)
    }

    private fun experimentLimit(route: Ranking) =
        if (variant == "E") route else route.copy(hits = route.hits.take(50))

    private fun ranked(texts: Map<Long,String>, terms: List<String>, label: String) =
        text.rank(texts, terms).map { Hit(it.documentId,it.score,"$label · " + it.matches, matchedTerms = it.matchedTerms) }

    private fun parallelSearch(query: String, terms: List<String>, cost: (java.math.BigDecimal?) -> Unit): List<Ranking> {
        val trace = MDC.get("queryId")
        val routes = linkedMapOf(
            "exact" to { text.exact(terms).map { Hit(it.documentId, it.score, "Exact · BM25 · " + it.matches, matchedTerms = it.matchedTerms) } },
            "fuzzy" to { text.fuzzy(terms).map { Hit(it.documentId, it.score, "Lijkt op · " + it.matches) } },
            "graph" to { rankGraph(graph.evidence(), terms) },
            "vector" to { semantic(query,cost) }
        )
        if (variant != "A") routes["facts"] = { ranked(facts.searchable(), terms, "Feiten") }
        if (variant in setOf("C","D","E")) {
            routes["compact"] = { ranked(compact.searchable(), terms, "Samenvatting en compacte tekst") }
            routes["compact-fuzzy"] = {
                compact.fuzzy(terms).map { Hit(it.key,it.value,"Compact · trigrammen") }.top()
            }
        }
        if (variant == "C") {
            routes.remove("exact")
            routes.remove("fuzzy")
        }
        return Executors.newVirtualThreadPerTaskExecutor().use { executor ->
            routes.map { (name, action) ->
                executor.submit<Ranking> {
                    if (trace != null) MDC.put("queryId", trace)
                    measure(name, action)
                }
            }.map { it.get() }
        }
    }

    private fun semantic(query: String, cost: (java.math.BigDecimal?) -> Unit): List<Hit> {
        val state = vector.status()
        check(state.indexed == state.documents) { "Onvolledige vectorindex" }
        return vector.searchWithCost(query,cost).map { Hit(it.documentId, it.score, "Beste passage · cosinus", it.passage) }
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
