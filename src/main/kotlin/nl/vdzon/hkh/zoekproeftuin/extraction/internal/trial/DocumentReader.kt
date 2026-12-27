package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.TrialRepository
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import nl.vdzon.hkh.zoekproeftuin.summary.Digests
import nl.vdzon.hkh.zoekproeftuin.summary.model.*
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.ObjectMapper
import nl.vdzon.hkh.zoekproeftuin.openai.OpenAi
import nl.vdzon.hkh.zoekproeftuin.codex.model.CodexAnswer
import kotlin.time.TimeSource

@Service
@Profile("trial")
internal class DocumentReader(
    private val api: OpenAi, private val codex: Codex, private val json: ObjectMapper, private val db: TrialRepository,
    private val summaries: Digests, private val tx: TransactionTemplate, ontology: Ontology,
    private val sources: TrialSources
) {
    private val log = LoggerFactory.getLogger(javaClass)
    companion object { const val VERSION = "trial43-2" }
    private val types by lazy { ontology.entityTypes() + ontology.relationTypes() + ontology.eventTypes() }
    private val codes by lazy { types.associate { it.id to it.id } }
    private val instructions by lazy {
        javaClass.getResource("/prompts/trial25.txt")!!.readText() +
            types.joinToString("\n") { it.id + " " + it.name }
    }

    /** Houd de verbinding met PostgreSQL vrij terwijl Codex leest. */
    fun read(doc: TrialDocument, method: String = "Codex"): String? {
        require(method in setOf("Codex", "OpenAI"))
        if (method == "Codex" && isLongOcr(doc)) return readLong(doc) { false }
        val model = if (method == "Codex") "gpt-6.1-terra" else "gpt-4.1-mini"
        val prompt = if (method == "Codex") retryInstructions(doc.id, model) else instructions +
            "\nGeef voor dit ene document alleen het JSON-object terug, zonder de buitenste array."
        val input = modelInput(json,doc)
        val start = TimeSource.Monotonic.markNow()
        val answer = request(method, model, prompt, input)
        val checked = answer?.let { decode(doc, it.text) }
        val issue = when {
            answer == null -> "$method heeft geen antwoord gegeven"
            checked == null -> "Ongeldige lezing"
            else -> null
        }
        val snapshot = json.writeValueAsString(mapOf("instructions" to prompt, "input" to input))
        val attempt = Attempt(doc.id,model,VERSION,snapshot,answer?.text,answer?.inputTokens,
            answer?.outputTokens,start.elapsedNow().inWholeMilliseconds,issue,method)
        return save(attempt,checked)
    }

    /** Geef bij een herlezing alleen afgekeurde codes terug, nooit de eerdere modeltekst. */
    private fun retryInstructions(id: Long, model: String): String {
        val previous = db.partial(id, model, VERSION) ?: return instructions
        val unknown = Regex("""\b[EGR]\d{3,5}\b""").findAll(previous).map { it.value }
            .filterNot { it in codes }.distinct().take(12).toList()
        if (unknown.isEmpty()) return instructions
        return instructions + "\nDe vorige lezing gebruikte ongeldige codes: " + unknown.joinToString() +
            ". Gebruik die nergens. Gebruik bij twijfel een gewoon Nederlands tekstlabel zonder nummer."
    }

    fun bundle(docs: List<TrialDocument>, pilot: Boolean, guided: Boolean): BundleResult =
        BundleReader(json, codex, ::decode, ::save).read(docs,
            if (guided && docs.size > 1) instructions + bundleGuidance else instructions, pilot, guided)

    private val bundleGuidance = "\n" + """

        Controleer elk ID als een zelfstandig document, ook het laatste. Gebruik geen gegevens uit andere IDs.
        Neem per bron in compressed alle inhoudelijke velden mee, met alle namen, locaties, jaren, nummers,
        makers, onderwerpen en bijzonderheden. Behoud de oorspronkelijke bewoording waar mogelijk.
        Loop voor elk ID de afzonderlijke zinnen én de metadata langs. Splits verschillende relaties en
        gebeurtenissen uit. Controleer expliciet wie of wat is afgebeeld, waar het ligt, wie er woonde,
        wanneer iets veranderde, maker en datering, en bij boeken auteur, onderwerp, uitgave en jaar.
        Alleen wat letterlijk is onderbouwd. Geen opvulling. Citeer precies uit één veld per citaat.
        Voor iedere naam en iedere bewering moet het citaat uniek terug te vinden zijn in dit ID.
        Gebruik bij een herhaald woord de hele unieke zin of de exacte volledige veldwaarde.
    """.trimIndent()

    fun readLong(doc: TrialDocument, pause: () -> Boolean): String? {
        val reader = LongOcrReader(json,db,sources,codex,codes,::decode)
        val (attempt,checked) = reader.read(doc,"gpt-6.1-terra",instructions,pause)
        return save(attempt,checked)
    }

    private fun save(attempt: Attempt, checked: CheckedReading?): String? {
        tx.executeWithoutResult {
            db.record(attempt,checked)
            checked?.reading?.let {
                summaries.save(DigestInput(Digest(attempt.documentId,it.summary,it.compressed),
                    attempt.model,attempt.prompt,attempt.method))
            }
        }
        log.info("stap=lezing duurMs={} in={} uit={} claims={} fout={}", attempt.duration,
            attempt.inputTokens,attempt.outputTokens,checked?.reading?.claims?.size,attempt.issue)
        return attempt.issue
    }

    /** Hoogstens één betaalde poging voor dit document. Nooit stilzwijgend wisselen. */
    private fun request(method: String, model: String, prompt: String, input: String): CodexAnswer? {
        if (method == "Codex") return codex.complete(model, prompt, input)
        require((prompt + input).toByteArray().size <= 100_000) { "Te groot voor de API-proef" }
        return try {
            val result = api.complete(model, prompt, input, 8192)
            CodexAnswer(result.text, result.inputTokens, result.outputTokens)
        } catch (e: Exception) {
            log.warn("stap=api_lezen fout={}", e.javaClass.simpleName)
            null
        }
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
