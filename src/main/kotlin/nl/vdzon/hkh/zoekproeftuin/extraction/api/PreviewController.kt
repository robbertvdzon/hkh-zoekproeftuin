package nl.vdzon.hkh.zoekproeftuin.extraction.api

import nl.vdzon.hkh.zoekproeftuin.extraction.FactPreview
import nl.vdzon.hkh.zoekproeftuin.extraction.api.model.PreviewRequest
import nl.vdzon.hkh.zoekproeftuin.extraction.model.Preview
import nl.vdzon.hkh.zoekproeftuin.extraction.model.PreviewQuery
import nl.vdzon.hkh.zoekproeftuin.extraction.model.Route
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

/** De eenmalige proef staat uit bij een gewone start. Een API-route vraagt afzonderlijke toestemming. */
@org.springframework.context.annotation.Profile("!trial")
@RestController
@ConditionalOnProperty(name = ["hkh.preview.enabled"], havingValue = "true")
internal class PreviewController(
    private val preview: FactPreview,
    @org.springframework.beans.factory.annotation.Value("\${hkh.preview.paid:false}") private val paid: Boolean
) {
    @PostMapping("/api/extraction/preview", consumes = ["application/json"])
    fun analyze(@RequestBody request: PreviewRequest): ResponseEntity<Preview> {
        val route = Route.entries.find { it.name == request.route } ?: return ResponseEntity.badRequest().build()
        if (!paid && route != Route.CODEX) return ResponseEntity.status(403).build()
        val query = PreviewQuery(request.sourceId, request.model, route)
        val answer = preview.analyze(query) ?: return ResponseEntity.status(503).build()
        return ResponseEntity.ok(answer)
    }
}
