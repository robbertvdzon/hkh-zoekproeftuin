package nl.vdzon.hkh.zoekproeftuin.extraction.api

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ExtractionRepository
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial.BundleExperiment
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Profile
import org.springframework.web.bind.annotation.*

/** Alleen op de lokale proefserver. Een proef leest uitsluitend bestaande resultaten opnieuw. */
@Profile("trial")
@ConditionalOnProperty(name = ["hkh.trial.bundles"], havingValue = "true")
@RestController
@RequestMapping("/api/trial/bundles", headers = ["X-HKH=local"])
internal class TrialBundleController(
    private val sources: TrialSources, private val db: ExtractionRepository, private val reader: BundleExperiment
) {
    @GetMapping
    fun ids(@RequestParam collection: String, @RequestParam pilot: Boolean): List<Long> {
        require(collection in setOf("beeldbank", "library"))
        val done = db.completed()
        return sources.current(collection).filter { (it in done) == pilot }
    }

    /** De standaardroute schrijft niets. Sla uitsluitend nog niet gekozen documenten op. */
    @PostMapping
    fun read(
        @RequestBody ids: List<Long>,
        @RequestParam(defaultValue = "true") pilot: Boolean,
        @RequestParam(defaultValue = "false") guided: Boolean
    ) = reader.bundle(current(ids, pilot), pilot, guided)

    private fun current(ids: List<Long>, pilot: Boolean): List<TrialDocument> {
        require(ids.size in 1..20 && ids.distinct().size == ids.size)
        val done = db.completed()
        require(ids.all { (it in done) == pilot })
        val docs = ids.map { requireNotNull(sources.findCurrent(it)) }
        val collection = docs.first().collection
        require(collection in setOf("beeldbank", "library"))
        require(docs.all { it.collection == collection && it.fields["ocr"].isNullOrBlank() })
        return docs
    }
}
