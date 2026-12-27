package nl.vdzon.hkh.zoekproeftuin.search.api

import nl.vdzon.hkh.zoekproeftuin.search.Search
import nl.vdzon.hkh.zoekproeftuin.search.api.model.SearchRequest
import nl.vdzon.hkh.zoekproeftuin.search.model.SearchQuery
import org.springframework.http.HttpStatus.BAD_REQUEST
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException

/** Alleen openbare broninformatie. Ranglijsten, prompts en beheergegevens blijven intern. */
@RestController
internal class PublicSearchController(private val search: Search) {
    @CrossOrigin(origins=["\${HKH_WEB_ORIGIN:http://localhost:8600}", "http://127.0.0.1:8600"])
    @PostMapping("/api/search")
    fun find(@RequestBody request: SearchRequest): Map<String, Any> {
        val text = request.text.trim()
        if (text.length !in 1..200 || text.none { it.isLetterOrDigit() }) throw ResponseStatusException(BAD_REQUEST)
        val result = search.search(SearchQuery(text))
        val hits = result.rankings.first { it.method == "combined" }.hits.take(10)
        return mapOf("hits" to hits.mapNotNull { result.documents[it.documentId] }.map {
            mapOf("collection" to it.collection, "number" to it.number, "title" to it.title, "snippet" to it.snippet)
        })
    }
}
