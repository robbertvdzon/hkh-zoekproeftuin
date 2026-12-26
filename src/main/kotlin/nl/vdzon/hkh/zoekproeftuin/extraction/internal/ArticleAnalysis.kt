package nl.vdzon.hkh.zoekproeftuin.extraction.internal

import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.codex.model.CodexAnswer
import nl.vdzon.hkh.zoekproeftuin.extraction.ArticleReadings
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ReadingRepository
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.Proposal
import nl.vdzon.hkh.zoekproeftuin.extraction.model.ArticleReading
import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceRecord
import java.security.MessageDigest
import java.util.HexFormat
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper

/** De import is al gecommit. Er staat geen databasetransactie open tijdens de CLI-aanroep. */
@Service
internal class ArticleAnalysis(
    private val readings: ReadingRepository,
    private val codex: Codex,
    private val json: ObjectMapper,
    ontology: Ontology
) : ArticleReadings {
    private val log = LoggerFactory.getLogger(javaClass)
    private val model = "gpt-6.1-terra"
    private val types by lazy { PreviewTypes(ontology) }
    private val instructions by lazy {
        val files = listOf("claims-2.txt", "preview.json", "article.txt")
        files.joinToString("\n") { javaClass.getResource("/prompts/$it")!!.readText() } +
            "\n" + types.instructions()
    }
    private val promptHash by lazy { hash(instructions) }

    override fun read(version: Long) = readings.read(version)
    override fun search(query: String) = readings.search(query)

    /** Eén lokale lezer tegelijk voorkomt dubbel verbruik bij dubbelklikken in deze POC. */
    @Synchronized
    fun analyze(version: Long, record: SourceRecord): ArticleReading? {
        read(version)?.let { return it }
        val text = json.writeValueAsString(record.fields)
        val inputHash = hash(text)
        val original = readings.original(inputHash, model, promptHash)
        val result = original?.copy(version = version, reusedFrom = original.version, inputTokens = 0, outputTokens = 0)
            ?: askTerra(version, record, text) ?: return null
        return readings.save(result, inputHash, promptHash)
    }

    private fun askTerra(version: Long, record: SourceRecord, text: String): ArticleReading? {
        val answer = codex.complete(model, instructions, text) ?: return null
        log.info("stap=artikel_gelezen invoerTokens={} uitvoerTokens={}", answer.inputTokens, answer.outputTokens)
        return try {
            validate(version, record, answer)
        } catch (error: RuntimeException) {
            log.warn("stap=artikel_afgekeurd fout={}", error.javaClass.simpleName)
            null
        }
    }

    private fun validate(version: Long, record: SourceRecord, answer: CodexAnswer): ArticleReading {
        val document = json.readTree(answer.text)
        val summary = document.path("summary")
        require(summary.isString && summary.asString().trim().length in 1..700)
        val facts = document.path("facts")
        require(facts.isArray && facts.size() <= 3)
        val claims = facts.toList().map {
            val proposal = json.treeToValue(it, Proposal::class.java)
            require(proposal.certainty in setOf("certain", "approximate", "uncertain"))
            types.classify(EvidenceCheck.assess(record, proposal), proposal)
        }
        return ArticleReading(version, summary.asString().trim(), claims, model,
            answer.inputTokens, answer.outputTokens, null)
    }

    private fun hash(text: String) =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.toByteArray()))
}
