package nl.vdzon.hkh.zoekproeftuin.extraction.api

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial.TrialService
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.Progress
import nl.vdzon.hkh.zoekproeftuin.summary.Digests
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.bind.annotation.*

@RestController
@Profile("trial")
@RequestMapping("/api/trial/readings")
internal class TrialReadingController(private val service: TrialService, private val digests: Digests) {
    @GetMapping("/completed") fun completed() = service.completed()

    @PostMapping("/{id}", headers=["X-HKH=local"])
    fun read(@PathVariable id: Long, @RequestParam method: String) = service.readOne(id, method)

    @GetMapping fun status() = service.progress()
    /** Lees hoogstens limit nieuwe documenten. Met collection blijven alle lezers binnen die collectie. */
    @PostMapping(headers=["X-HKH=local"])
    fun start(@RequestParam(required = false) limit: Int? = null,
              @RequestParam(defaultValue = "7") readers: Int = 7,
              @RequestParam(required = false) collection: String? = null): Progress {
        if (readers != 7 && readers != 14) throw ResponseStatusException(HttpStatus.BAD_REQUEST)
        if (limit != null && limit <= 0) throw ResponseStatusException(HttpStatus.BAD_REQUEST)
        return try {
            service.start(limit, readers, collection)
        } catch (e: IllegalArgumentException) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Onbekende collectie", e)
        }
    }
    @PostMapping("/pause", headers=["X-HKH=local"]) fun pause() = service.requestPause()
    @PostMapping("/claims/{id}/flag", headers=["X-HKH=local"], consumes=["text/plain"])
    fun flag(@PathVariable id: Long, @RequestBody reason: String) =
        if (reason.isBlank() || reason.length > 500) org.springframework.http.ResponseEntity.badRequest().build<Void>()
        else if (service.flag(id, reason)) org.springframework.http.ResponseEntity.noContent().build<Void>()
        else org.springframework.http.ResponseEntity.status(409).build<Void>()

    @GetMapping("/document/{id}")
    fun document(@PathVariable id: Long) = mapOf(
        "source" to service.document(id), "digest" to digests.find(id), "claims" to service.findings(id)
    )

    @GetMapping("/search") fun search(@RequestParam(defaultValue="") q: String) =
        mapOf("claims" to service.search(q), "summaries" to digests.search(q))
}
