package nl.vdzon.hkh.zoekproeftuin.source.api

import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.source.api.model.DocumentImportResponse
import nl.vdzon.hkh.zoekproeftuin.source.api.model.TrialImportResponse
import nl.vdzon.hkh.zoekproeftuin.source.internal.TrialImporter
import org.springframework.context.annotation.Profile
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@Profile("trial")
@RequestMapping("/api/trial/sources")
internal class TrialSourceController(
    private val sources: TrialSources,
    private val importer: TrialImporter
) {
    @PostMapping("/import", headers = ["X-HKH=local"])
    fun importSelection() = report(importer.importSelection())

    @PostMapping("/daily", headers = ["X-HKH=local"])
    fun daily() = report(importer.importDaily())

    private fun report(results: List<nl.vdzon.hkh.zoekproeftuin.source.internal.database.model.TrialImport>): TrialImportResponse {
        val changed = results.count { it.changed }
        val skipped = results.count { it.skipped }
        return TrialImportResponse(results.size, changed, results.size - changed - skipped, skipped)
    }

    @PostMapping("/import/{collection}/{number}", headers = ["X-HKH=local"])
    fun importOne(@PathVariable collection: String, @PathVariable number: String): ResponseEntity<DocumentImportResponse> {
        val result = importer.importOne(collection, number) ?: return ResponseEntity.notFound().build()
        if (result.skipped) return ResponseEntity.status(409).build()
        return ResponseEntity.ok(DocumentImportResponse(result.documentId, result.changed))
    }

    @GetMapping("/{id}")
    fun read(@PathVariable id: Long) = sources.find(id)?.let {
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(it)
    } ?: ResponseEntity.notFound().build()

    @GetMapping
    fun search(@RequestParam(defaultValue = "") q: String, @RequestParam(defaultValue = "0") offset: Int) =
        if (q.length > 200 || offset < 0) ResponseEntity.badRequest().build()
        else ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(sources.search(q, offset))
}
