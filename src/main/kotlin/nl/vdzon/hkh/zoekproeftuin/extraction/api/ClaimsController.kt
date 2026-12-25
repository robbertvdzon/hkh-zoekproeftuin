package nl.vdzon.hkh.zoekproeftuin.extraction.api

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.ClaimReader
import org.slf4j.LoggerFactory
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

internal data class SearchRequest(val text: String, val state: String, val method: String, val offset: Int)

internal data class ClaimResponse(
    val id: Long, val source: String, val line: Int, val method: String, val version: String,
    val subject: String, val relation: String, val value: String, val year: Int?, val certainty: String,
    val status: String, val reason: String, val evidence: String, val field: String?,
    val start: Int?, val context: String?,
)

internal data class SearchResponse(val results: List<ClaimResponse>, val more: Boolean)

@RestController
internal class ClaimsController(private val reader: ClaimReader) {
    private val log = LoggerFactory.getLogger(javaClass)

    @PostMapping("/api/claims/search", consumes = ["application/json"])
    fun search(@RequestBody query: SearchRequest): ResponseEntity<SearchResponse> {
        if (query.text.length > 200 || query.offset < 0) return ResponseEntity.badRequest().build()
        val rows = reader.find(query.text.trim(), query.state, query.method, query.offset)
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
