package nl.vdzon.hkh.zoekproeftuin.source.api

import nl.vdzon.hkh.zoekproeftuin.source.ZcbsSources
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceQuery
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

/** Lokale inspectie van een onveranderlijke versie, inclusief beheerinformatie. */
@org.springframework.context.annotation.Profile("!trial")
@RestController
@RequestMapping("/api/sources/versions", headers = ["X-HKH=local"])
internal class VersionController(private val sources: ZcbsSources) {
    @GetMapping("/{id}")
    fun read(@PathVariable id: Long) = sources.read(id)?.let {
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(it)
    } ?: ResponseEntity.notFound().build()

    @GetMapping
    fun search(@RequestParam(defaultValue = "") q: String, @RequestParam(defaultValue = "") collection: String,
               @RequestParam(defaultValue = "0") offset: Int) =
        if (offset < 0 || q.length > 200) ResponseEntity.badRequest().build()
        else ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(sources.search(SourceQuery(q, collection, offset)))
}
