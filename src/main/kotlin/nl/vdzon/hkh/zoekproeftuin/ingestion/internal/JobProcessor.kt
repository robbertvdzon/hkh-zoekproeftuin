package nl.vdzon.hkh.zoekproeftuin.ingestion.internal

import nl.vdzon.hkh.zoekproeftuin.extraction.DocumentExtraction
import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.database.JobRepository
import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model.JobOutcome
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources

/** Reserveer één document. Een crash tussen opslag en afronding laat RUNNING achter.
 * De volgende synchronisatie controleert of er al een gekozen lezing bestaat. */
internal class JobProcessor(
    private val sources: TrialSources,
    private val reader: DocumentExtraction,
    private val jobs: JobRepository
) {
    fun process(id: Long, method: String, manual: Boolean, paused: () -> Boolean): String? {
        check(jobs.begin(id, manual))
        val current = sources.findCurrent(id)
        if (current == null) {
            jobs.finish(id, JobOutcome.SUPERSEDED)
            return null
        }
        val error = reader.read(current, method, paused)
        val outcome = if (error == null) JobOutcome.DONE else JobOutcome.RETRY
        jobs.finish(id, outcome, error)
        return error
    }
}
