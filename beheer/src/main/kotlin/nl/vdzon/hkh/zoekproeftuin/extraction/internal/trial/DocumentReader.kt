package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.extraction.DocumentExtraction
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ExtractionRepository
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper
import kotlin.time.TimeSource

@Service
@Profile("trial")
internal class DocumentReader(
    private val prompts: ReadingPrompts,
    private val model: ReadingModel,
    private val parser: ReadingParser,
    private val store: ReadingStore,
    private val db: ExtractionRepository,
    private val json: ObjectMapper,
    private val sources: TrialSources,
    private val codex: Codex
) : DocumentExtraction {
    override fun completed() = db.completed()

    override fun read(doc: TrialDocument, method: String, paused: () -> Boolean): String? {
        val name = model.name(method)
        if (method == "Codex" && isLongOcr(doc)) return readParts(doc, name, paused)
        val instructions = prompts.forDocument(doc, name, method)
        val input = modelInput(json, doc)
        val start = TimeSource.Monotonic.markNow()
        val answer = model.request(method, name, instructions, input)
        val checked = answer?.let { parser.decode(doc, it.text) }
        val issue = when {
            answer == null -> "$method heeft geen antwoord gegeven"
            checked == null -> "Ongeldige lezing"
            else -> null
        }
        val snapshot = json.writeValueAsString(mapOf("instructions" to instructions, "input" to input))
        val attempt = Attempt(doc.id, name, ReadingPrompts.VERSION, snapshot, answer?.text,
            answer?.inputTokens, answer?.outputTokens, start.elapsedNow().inWholeMilliseconds, issue, method)
        return store.save(attempt, checked)
    }

    private fun readParts(doc: TrialDocument, name: String, paused: () -> Boolean): String? {
        val reader = LongOcrReader(json, db, sources, codex, prompts.codes, parser::decode)
        val (attempt, checked) = reader.read(doc, name, prompts.build(doc.collection), paused)
        return store.save(attempt, checked)
    }
}
