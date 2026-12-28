package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ExtractionRepository
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.summary.Digests
import nl.vdzon.hkh.zoekproeftuin.summary.model.*
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate

@Service
@Profile("trial")
internal class ReadingStore(
    private val db: ExtractionRepository,
    private val summaries: Digests,
    private val tx: TransactionTemplate
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun save(attempt: Attempt, checked: CheckedReading?): String? {
        tx.executeWithoutResult {
            val runId = db.record(attempt, checked)
            if (checked != null) {
                val reading = checked.reading
                val digest = Digest(attempt.documentId, reading.summary, reading.compressed)
                summaries.save(DigestInput(digest, attempt.model, attempt.prompt, attempt.method, runId))
            }
        }
        log.info("stap=lezing duurMs={} in={} uit={} claims={} fout={}", attempt.duration,
            attempt.inputTokens, attempt.outputTokens, checked?.reading?.claims?.size, attempt.issue)
        return attempt.issue
    }
}
