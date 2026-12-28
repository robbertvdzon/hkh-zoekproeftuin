package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ExtractionRepository
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.slf4j.LoggerFactory
import tools.jackson.databind.ObjectMapper
import kotlin.time.TimeSource

internal fun isLongOcr(doc: TrialDocument) = doc.fields["ocr"].orEmpty().length > 100_000

/** Eén instantie per lang document. Tussenstanden bevatten alle ruwe deelantwoorden.
 * Alleen de laatst verrichte aanroep telt mee voor het tokenverbruik van elke rij. */
internal class LongOcrReader(
    private val json: ObjectMapper, private val db: ExtractionRepository, private val sources: TrialSources,
    private val codex: Codex, private val types: Map<String,String>,
    private val decode: (TrialDocument,String) -> CheckedReading?
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** Geef de eindpoging en alleen een complete lezing terug voor transactionele opslag.
     * Eerdere geldige delen van dezelfde documentversie worden opnieuw gecontroleerd. */
    fun read(doc: TrialDocument, model: String, prompt: String, pause: () -> Boolean): Pair<Attempt,CheckedReading?> {
        val text = doc.fields.getValue("ocr")
        val parts = splitOcr(text)
        val version = ReadingPrompts.VERSION + "-parts1"
        val instructions = prompt + "\n" + javaClass.getResource("/prompts/long-ocr.txt")!!.readText()
        val snapshot = json.writeValueAsString(mapOf("instructions" to instructions,
            "input" to modelInput(json,doc), "parts" to parts))
        val previous = db.partial(doc.id,model,version)?.let { json.readValue(it, Array<PartAnswer>::class.java) }
        val answers = mutableListOf<PartAnswer>()
        val merged = LongOcr(doc)
        for ((index,part) in parts.withIndex()) {
            val slice = doc.copy(fields = doc.fields + ("ocr" to text.substring(part.start,part.end)))
            val stored = previous?.getOrNull(index)?.takeIf { it.part == part }
            val valid = stored?.let { decode(slice,it.raw) }
            if (stored != null && valid != null && index < parts.lastIndex) {
                merged.append(part,valid)
                answers.add(stored)
                continue
            }
            val start = TimeSource.Monotonic.markNow()
            val active = !pause() && sources.findCurrent(doc.id) != null
            val answer = if (active) codex.complete(model,instructions,modelInput(json,slice)) else null
            if (answer != null) answers.add(PartAnswer(part,answer.text))
            val checked = answer?.let { decode(slice,it.text) }
            val issue = when {
                !active -> "Codex gepauzeerd of document gewijzigd"
                answer == null -> "Codex heeft geen antwoord gegeven"
                checked == null -> "Ongeldige deellezing"
                index < parts.lastIndex -> "Codex tussenstand"
                else -> null
            }
            val attempt = Attempt(doc.id,model,version,snapshot,json.writeValueAsString(answers),
                answer?.inputTokens,answer?.outputTokens,start.elapsedNow().inWholeMilliseconds,issue)
            log.info("stap=deellezing deel={} totaal={} duurMs={} fout={}",index+1,parts.size,attempt.duration,checked==null)
            if (checked == null) return attempt to null
            merged.append(part,checked)
            if (index == parts.lastIndex) return attempt to merged.finish(types)
            db.record(attempt,null)
        }
        error("Geen OCR om op te delen")
    }
}

internal fun modelInput(json: ObjectMapper, doc: TrialDocument) =
    json.writeValueAsString(listOf(mapOf("id" to doc.id, "collection" to doc.collection, "fields" to doc.fields)))
