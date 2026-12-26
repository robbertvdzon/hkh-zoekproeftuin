package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.TrialRepository
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import nl.vdzon.hkh.zoekproeftuin.summary.Digests
import nl.vdzon.hkh.zoekproeftuin.summary.model.*
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.ObjectMapper
import kotlin.time.TimeSource

@Service
@Profile("trial")
internal class DocumentReader(
    private val codex: Codex, private val json: ObjectMapper, private val db: TrialRepository,
    private val summaries: Digests, private val tx: TransactionTemplate, ontology: Ontology
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val model = "gpt-6.1-terra"
    companion object { const val VERSION = "trial25-2" }
    private val types by lazy { ontology.entityTypes() + ontology.relationTypes() + ontology.eventTypes() }
    private val codes by lazy { types.associate { it.id to it.id } }
    private val instructions by lazy {
        javaClass.getResource("/prompts/trial25.txt")!!.readText() +
            types.joinToString("\n") { it.id + " " + it.name }
    }

    /** Houd de verbinding met PostgreSQL vrij terwijl Codex leest. */
    fun read(doc: TrialDocument): String? {
        val input = json.writeValueAsString(listOf(mapOf("id" to doc.id, "collection" to doc.collection, "fields" to doc.fields)))
        val start = TimeSource.Monotonic.markNow()
        val answer = codex.complete(model, instructions, input)
        val checked = answer?.let { decode(doc, it.text) }
        val issue = when {
            answer == null -> "Codex heeft geen antwoord gegeven"
            checked == null -> "Ongeldige lezing"
            else -> null
        }
        val snapshot = json.writeValueAsString(mapOf("instructions" to instructions, "input" to input))
        val attempt = Attempt(doc.id,model,VERSION,snapshot,answer?.text,answer?.inputTokens,
            answer?.outputTokens,start.elapsedNow().inWholeMilliseconds,issue)
        tx.executeWithoutResult {
            db.record(attempt,checked)
            checked?.reading?.let {
                summaries.save(DigestInput(Digest(doc.id,it.summary,it.compressed),model,VERSION))
            }
        }
        log.info("stap=lezing duurMs={} in={} uit={} claims={} fout={}", attempt.duration,
            attempt.inputTokens,attempt.outputTokens,checked?.reading?.claims?.size,issue)
        return issue
    }

    private fun decode(doc: TrialDocument, raw: String): CheckedReading? = try {
        val root = json.readTree(raw.trim().removePrefix("```json").removeSuffix("```"))
        val node = if (root.isArray) root.toList().single() else root
        val result = json.treeToValue(node, Reading::class.java)
        require(result.id == doc.id)
        Evidence(doc.fields).check(result,codes)
    } catch (e: RuntimeException) {
        log.warn("stap=antwoord_controleren fout={}", e.javaClass.simpleName)
        null
    }
}
