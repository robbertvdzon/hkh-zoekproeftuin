package nl.vdzon.hkh.zoekproeftuin.archive.api

import nl.vdzon.hkh.zoekproeftuin.archive.FactArchive
import nl.vdzon.hkh.zoekproeftuin.archive.DocumentIndex
import nl.vdzon.hkh.zoekproeftuin.archive.model.Search
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException

@org.springframework.context.annotation.Profile("!trial")
@RestController
@RequestMapping("/api/archive")
internal class ArchiveController(private val archive: FactArchive, private val index: DocumentIndex) {
    private val log = LoggerFactory.getLogger(javaClass)

    @GetMapping("/stats")
    fun inventory() = archive.inventory()

    @PostMapping("/import", headers = ["X-HKH=local"], consumes = ["application/json"])
    fun sync() = try {
        archive.sync()
    } catch (error: Exception) {
        log.warn("stap=import_mislukt type={}", error.javaClass.simpleName)
        val status = if (error is IllegalStateException) HttpStatus.CONFLICT else HttpStatus.UNPROCESSABLE_ENTITY
        throw ResponseStatusException(status)
    }

    @GetMapping("/facts")
    fun facts(
        @RequestParam(defaultValue = "") q: String,
        @RequestParam(defaultValue = "") collection: String,
        @RequestParam(defaultValue = "") confidence: String,
        @RequestParam(defaultValue = "") predicate: String,
        @RequestParam(defaultValue = "0") offset: Int,
        @RequestParam(defaultValue = "25") limit: Int
    ) = archive.search(Search(q.trim(), collection, confidence, predicate, offset, limit))

    @GetMapping("/documents")
    fun documents(
        @RequestParam(defaultValue = "") q: String,
        @RequestParam(defaultValue = "") collection: String,
        @RequestParam(defaultValue = "0") offset: Int,
        @RequestParam(defaultValue = "25") limit: Int
    ) = index.documents(Search(q.trim(), collection, "", "", offset, limit))

    @GetMapping("/documents/{id}/facts")
    fun documentFacts(@PathVariable id: String) = index.facts(id)

    @GetMapping("/documents/{id}")
    fun document(@PathVariable id: String) =
        archive.document(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)

    @GetMapping("/documents/{id}/evidence/{owner}")
    fun evidence(@PathVariable id: String, @PathVariable owner: String) =
        archive.evidence(id, owner).ifEmpty { throw ResponseStatusException(HttpStatus.NOT_FOUND) }
}
