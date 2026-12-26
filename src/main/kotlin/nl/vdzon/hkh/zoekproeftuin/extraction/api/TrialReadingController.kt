package nl.vdzon.hkh.zoekproeftuin.extraction.api

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial.TrialService
import nl.vdzon.hkh.zoekproeftuin.summary.Digests
import org.springframework.context.annotation.Profile
import org.springframework.web.bind.annotation.*

@RestController
@Profile("trial")
@RequestMapping("/api/trial/readings")
internal class TrialReadingController(private val service: TrialService, private val digests: Digests) {
    @GetMapping fun status() = service.progress()
    @PostMapping(headers=["X-HKH=local"]) fun start() = service.start()
    @PostMapping("/pause", headers=["X-HKH=local"]) fun pause() = service.requestPause()
    @GetMapping("/document/{id}")
    fun document(@PathVariable id: Long) = mapOf(
        "source" to service.document(id), "digest" to digests.find(id), "claims" to service.findings(id)
    )

    @GetMapping("/search") fun search(@RequestParam(defaultValue="") q: String) =
        mapOf("claims" to service.search(q), "summaries" to digests.search(q))
}
