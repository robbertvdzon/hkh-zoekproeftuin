package nl.vdzon.hkh.zoekproeftuin.management.internal

import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.extraction.QualityControl
import nl.vdzon.hkh.zoekproeftuin.extraction.ReadingIndex
import nl.vdzon.hkh.zoekproeftuin.extraction.model.Assessment
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.summary.Digests
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper

@Service
@Profile("trial")
internal class DocumentReview(
    private val sources: TrialSources, private val readings: ReadingIndex, private val summaries: Digests,
    private val control: QualityControl, private val codex: Codex, private val json: ObjectMapper
) {
    fun review(doc: Long, run: Long): Boolean {
        require(doc in sources.currentIds())
        val input = json.writeValueAsString(mapOf(
            "velden" to requireNotNull(sources.find(doc)).fields,
            "teksten" to requireNotNull(summaries.find(doc)),
            "feiten" to readings.findings(listOf(doc)).map {
                mapOf("id" to it.claimId, "soort" to it.kind, "tekst" to it.description, "passages" to it.passages)
            }
        ))
        val prompt = javaClass.getResource("/prompts/check-document.txt")!!.readText()
        val model = "gpt-6-astra"
        val answer = codex.complete(model, prompt, input) ?: return false
        val snapshot = json.writeValueAsString(mapOf("instructions" to prompt, "input" to input,
            "inputTokens" to answer.inputTokens, "outputTokens" to answer.outputTokens))
        return control.assess(Assessment(doc, run, null, "document", model, "advies", answer.text, snapshot))
    }
}
