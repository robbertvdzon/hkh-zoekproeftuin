package nl.vdzon.hkh.zoekproeftuin.extraction.api

import nl.vdzon.hkh.zoekproeftuin.extraction.api.model.SearchResponse
import nl.vdzon.hkh.zoekproeftuin.extraction.api.model.ClaimResponse
import nl.vdzon.hkh.zoekproeftuin.extraction.api.model.SearchRequest
import nl.vdzon.hkh.zoekproeftuin.extraction.Claims
import nl.vdzon.hkh.zoekproeftuin.extraction.model.ClaimQuery
import org.slf4j.LoggerFactory
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@org.springframework.context.annotation.Profile("!trial")
@RestController
internal class ClaimsController(private val reader: Claims) {
    private val log = LoggerFactory.getLogger(javaClass)

    @PostMapping("/api/claims/search", consumes = ["application/json"])
    fun search(@RequestBody query: SearchRequest): ResponseEntity<SearchResponse> {
        if (query.text.length > 200 || query.offset < 0) return ResponseEntity.badRequest().build()
        val rows = reader.search(ClaimQuery(query.text.trim(), query.state, query.method, query.offset))
        val results = rows.take(20).map { row ->
            val claim = row.claim
            ClaimResponse(row.id, row.source, row.line, row.method, row.version,
                claim.subject, claim.predicate, claim.objectValue, claim.year, claim.certainty,
                claim.status, claim.reason, claim.evidence, row.field, claim.startOffset, row.context)
        }
        log.info("stap=beweringen_gevonden aantal={} meer={}", results.size, rows.size > 20)
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(SearchResponse(results, rows.size > 20))
    }
}
