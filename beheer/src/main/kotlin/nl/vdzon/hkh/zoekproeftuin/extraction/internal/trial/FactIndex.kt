package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.extraction.ReadingIndex
import nl.vdzon.hkh.zoekproeftuin.extraction.TrialFacts
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ExtractionRepository
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service

@Service
@Profile("trial")
internal class FactIndex(private val sources: TrialSources, private val db: ExtractionRepository) : TrialFacts, ReadingIndex {
    private val log = org.slf4j.LoggerFactory.getLogger(javaClass)

    override fun findings(ids: List<Long>) = db.search("", ids, Int.MAX_VALUE)

    fun flag(claimId: Long, reason: String): Boolean {
        require(reason.isNotBlank() && reason.length <= 500)
        val changed = db.flag(claimId, reason.trim())
        log.info("stap=bewering_markeren gewijzigd={}", changed)
        return changed
    }

    fun document(id: Long) = requireNotNull(sources.find(id))
    fun findings(id: Long) = db.search("", listOf(id), Int.MAX_VALUE)

    override fun search(query: String) = db.search(query, sources.currentIds())
    override fun graphInput() = db.graph(sources.currentIds().toSet())

    fun completed() = db.completed()
}
