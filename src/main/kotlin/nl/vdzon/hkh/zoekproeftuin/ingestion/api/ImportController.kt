package nl.vdzon.hkh.zoekproeftuin.ingestion.api

import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.ImportCoordinator
import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model.Progress
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.bind.annotation.*

@RestController
@Profile("trial")
@RequestMapping("/api/trial/readings")
internal class ImportController(private val service: ImportCoordinator) {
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
    /** De lokale bewaker meet het abonnement en controleert de vorige groep. */
    @PostMapping("/advance", headers = ["X-HKH=local"])
    fun advance(
        @RequestParam readers: Int,
        @RequestParam room: Int,
        @RequestParam retried: Boolean,
        @RequestParam(required = false) selection: List<String>?
    ) = service.advance(selection.orEmpty(), readers, room, retried)

    @PostMapping("/pause", headers=["X-HKH=local"]) fun pause() = service.requestPause()
}
