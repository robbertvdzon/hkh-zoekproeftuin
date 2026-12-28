package nl.vdzon.hkh.zoekproeftuin.ontology.api

import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.ontology.model.TypeKind
import nl.vdzon.hkh.zoekproeftuin.ontology.model.TypeQuery
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException

@RestController
@RequestMapping("/api/ontology")
internal class OntologyController(private val ontology: Ontology) {
    @GetMapping
    fun search(
        @RequestParam(defaultValue = "") q: String,
        @RequestParam(required = false) kind: TypeKind?,
        @RequestParam(defaultValue = "0") offset: Int,
        @RequestParam(defaultValue = "20") limit: Int
    ) = ontology.search(query(q, kind, offset, limit))

    private fun query(text: String, kind: TypeKind?, offset: Int, limit: Int) = try {
        TypeQuery(text, kind, offset, limit)
    } catch (error: IllegalArgumentException) {
        throw ResponseStatusException(HttpStatus.BAD_REQUEST)
    }
}
