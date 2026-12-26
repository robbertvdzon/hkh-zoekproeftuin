package nl.vdzon.hkh.zoekproeftuin.inspection.api

import nl.vdzon.hkh.zoekproeftuin.inspection.InspectionSnapshot
import nl.vdzon.hkh.zoekproeftuin.inspection.model.PageQuery
import org.slf4j.LoggerFactory
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException

@RestController
@RequestMapping("/api/inspection/data", "/api/inspection/snapshot")
internal class SnapshotController(private val snapshot: InspectionSnapshot) {
    private val log = LoggerFactory.getLogger(javaClass)

    @GetMapping
    fun catalog() = local(snapshot.catalog())

    @GetMapping("/rows")
    fun rows(@RequestParam params: Map<String, String>) = try {
        val query = PageQuery(
            requireNotNull(params["table"]), params.getOrDefault("page", "1").toInt(),
            params.getOrDefault("size", "25").toInt(), params - setOf("table", "page", "size")
        )
        val result = snapshot.search(query)
        log.info("stap=tabel_lezen pagina={} aantal={} filters={}", query.page, result?.rows?.size, query.keys.size)
        local(result)
    } catch (error: IllegalArgumentException) {
        throw ResponseStatusException(HttpStatus.BAD_REQUEST)
    }

    private fun <T : Any> local(data: T?): ResponseEntity<T> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(data ?: throw ResponseStatusException(HttpStatus.NOT_FOUND))
}
