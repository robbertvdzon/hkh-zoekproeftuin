package nl.vdzon.hkh.zoekproeftuin.management.api

import nl.vdzon.hkh.zoekproeftuin.extraction.model.Correction
import nl.vdzon.hkh.zoekproeftuin.management.internal.ArchiveManagement
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus.*
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException

@RestController
@Profile("trial")
@RequestMapping("/api/management")
internal class ManagementController(private val service: ArchiveManagement) {
    @GetMapping
    fun overview(@RequestParam kind: String, @RequestParam(defaultValue="") collection: String, @RequestParam(defaultValue="0") offset: Int): Map<String, Any> {
        if (kind !in setOf("entity", "pending", "claim", "all") || offset < 0) throw ResponseStatusException(BAD_REQUEST)
        return service.overview(kind, offset, collection)
    }

    @PostMapping("/claim/{id}/advice", headers=["X-HKH=local"])
    fun advise(@PathVariable id: Long) = service.advise(id) ?: throw ResponseStatusException(NOT_FOUND)

    @PostMapping("/{kind:entity|claim}/{id}", headers=["X-HKH=local"])
    @ResponseStatus(NO_CONTENT)
    fun change(@PathVariable kind: String, @PathVariable id: Long, @RequestBody request: Correction) {
        val change = request.copy(replacement = request.replacement.trim(), reason = request.reason.trim())
        if (change.reason.length !in 1..500 || change.replacement.length !in 1..2000 ||
            (kind == "claim" && change.replacement == change.previous)) throw ResponseStatusException(BAD_REQUEST)
        if (!service.apply(kind == "entity", id, change)) throw ResponseStatusException(CONFLICT)
    }
}
