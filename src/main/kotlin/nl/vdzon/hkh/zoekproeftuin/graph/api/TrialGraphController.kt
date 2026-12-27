package nl.vdzon.hkh.zoekproeftuin.graph.api

import nl.vdzon.hkh.zoekproeftuin.graph.TrialGraph
import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphDecision
import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphQuery
import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException

@RestController
@Profile("trial")
@RequestMapping("/api/trial/graph")
internal class TrialGraphController(private val graph: TrialGraph, private val ontology: Ontology) {
    @GetMapping("/types")
    fun types() = (ontology.entityTypes() + ontology.relationTypes() + ontology.eventTypes())
        .associate { it.id to it.name }

    @GetMapping
    fun search(
        @RequestParam(defaultValue = "") q: String,
        @RequestParam(defaultValue = "0") offset: Int,
        @RequestParam(defaultValue = "25") limit: Int
    ) = graph.search(GraphQuery(q, offset, limit))

    @GetMapping("/related/{documentId}")
    fun related(@PathVariable documentId: Long) = graph.related(documentId)

    @GetMapping("/groups/{id}")
    fun group(@PathVariable id: Long) =
        graph.group(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)

    @GetMapping("/nodes/{id}")
    fun explore(@PathVariable id: Long) =
        graph.explore(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)

    @PostMapping("/rebuild", headers=["X-HKH=local"])
    fun rebuild() = graph.rebuild()

    @PostMapping("/matches/{id}", headers=["X-HKH=local"])
    fun decide(@PathVariable id: Long, @RequestBody request: GraphDecision) =
        graph.decide(id, request) ?: throw ResponseStatusException(HttpStatus.CONFLICT)

    @ExceptionHandler(IllegalArgumentException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalid() = Unit
}
