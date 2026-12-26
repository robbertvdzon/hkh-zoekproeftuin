package nl.vdzon.hkh.zoekproeftuin.graph.api

import nl.vdzon.hkh.zoekproeftuin.archive.FactArchive
import nl.vdzon.hkh.zoekproeftuin.archive.DocumentIndex
import nl.vdzon.hkh.zoekproeftuin.archive.model.Search
import nl.vdzon.hkh.zoekproeftuin.graph.KnowledgeGraph
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException

@org.springframework.context.annotation.Profile("!trial")
@RestController
@RequestMapping("/api/graph")
internal class GraphController(
    private val archive: FactArchive,
    private val graph: KnowledgeGraph,
    private val index: DocumentIndex
) {
    @GetMapping("/related")
    fun related(
        @RequestParam document: String,
        @RequestParam(defaultValue = "0") offset: Int,
        @RequestParam(defaultValue = "10") limit: Int
    ): List<nl.vdzon.hkh.zoekproeftuin.archive.model.RelatedDocument> {
        require(offset >= 0 && limit in 1..100)
        return index.related(document, offset, limit)
    }

    @GetMapping("/nodes")
    fun find(
        @RequestParam(defaultValue = "") q: String,
        @RequestParam(defaultValue = "") collection: String,
        @RequestParam(defaultValue = "0") offset: Int,
        @RequestParam(defaultValue = "25") limit: Int
    ) = archive.nodes(Search(q.trim(), collection, "", "", offset, limit))

    @GetMapping("/neighborhood")
    fun neighborhood(
        @RequestParam document: String,
        @RequestParam node: String,
        @RequestParam(defaultValue = "1") depth: Int,
        @RequestParam(defaultValue = "both") direction: String
    ): nl.vdzon.hkh.zoekproeftuin.graph.model.Neighborhood {
        if (depth !in 1..3 || direction !in setOf("in", "out", "both")) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST)
        }
        return graph.explore(document, node, depth, direction) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
    }
}
