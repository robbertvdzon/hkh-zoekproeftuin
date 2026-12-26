package nl.vdzon.hkh.zoekproeftuin.search.api

import nl.vdzon.hkh.zoekproeftuin.search.Search
import nl.vdzon.hkh.zoekproeftuin.search.api.model.SearchRequest
import nl.vdzon.hkh.zoekproeftuin.search.model.SearchQuery
import org.springframework.context.annotation.Profile
import org.springframework.web.bind.annotation.*
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException

@RestController
@Profile("trial")
internal class SearchController(private val search: Search) {
    @PostMapping("/api/trial/search", headers = ["X-HKH=local"])
    fun find(@RequestBody request: SearchRequest) = request.text.trim().let { text ->
        if (text.length !in 1..200 || text.none { it.isLetterOrDigit() })
            throw ResponseStatusException(HttpStatus.BAD_REQUEST)
        search.search(SearchQuery(text))
    }
}
