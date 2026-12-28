package nl.vdzon.hkh.zoekproeftuin.extraction.api

import nl.vdzon.hkh.zoekproeftuin.extraction.api.model.ImportRequest
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.ImportCommand
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.LocalTrial
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import java.nio.file.Files
import java.nio.file.Path

/** Beide lokale opdrachten wachten op voltooiing. Alleen de server kiest de bestandspaden. */
@org.springframework.context.annotation.Profile("!trial")
@RestController
@RequestMapping("/api/extraction",headers=["X-HKH=local"])
internal class ExtractionController(
    private val importer: ImportCommand, private val trial: LocalTrial,
    @Value("\${hkh.archive:bronmateriaal}") private val directory: String,
    @Value("\${hkh.analyses:prive/analyses.jsonl}") private val cache: String
) {
    @PostMapping("/import", consumes=["application/json"])
    fun importArchive(@RequestBody request: ImportRequest): Map<String,Int> {
        val archive = Path.of(directory)
        val analyses = if (request.includeCachedAnalyses) Path.of(cache) else null
        if (!Files.isDirectory(archive) || (analyses!=null && !Files.isRegularFile(analyses))) {
            throw ResponseStatusException(HttpStatus.CONFLICT,"Controleer de lokale importinstellingen")
        }
        return mapOf("described" to importer.importArchive(archive,analyses))
    }

    @PostMapping("/local-trial")
    fun localTrial() = mapOf("newAnalyses" to trial.analyzeSample())
}
