package nl.vdzon.hkh.zoekproeftuin.extraction.internal

import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.extraction.FactPreview
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.Proposal
import nl.vdzon.hkh.zoekproeftuin.extraction.model.*
import nl.vdzon.hkh.zoekproeftuin.openai.OpenAi
import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.openrouter.OpenRouter
import nl.vdzon.hkh.zoekproeftuin.source.PublicSources
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceRecord
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper

@Service
internal class SingleSourcePreview(
    private val sources: PublicSources,
    private val codex: Codex,
    private val openAi: OpenAi,
    private val router: OpenRouter,
    private val json: ObjectMapper,
    ontology: Ontology
) : FactPreview {
    private val types by lazy { PreviewTypes(ontology) }
    private val instructions by lazy {
        val prompt = javaClass.getResource("/prompts/claims-2.txt")!!.readText()
        val schema = javaClass.getResource("/prompts/preview.json")!!.readText()
        "$prompt\n$schema\n" + types.instructions()
    }

    override fun analyze(query: PreviewQuery): Preview? {
        val source = requireNotNull(sources.findPublicText(query.sourceId, false))
        val text = source.text
        return when (query.route) {
            Route.CODEX -> codex.complete(query.model, instructions, text)?.let {
                preview(text, it.text, it.inputTokens, it.outputTokens)
            }
            Route.OPENAI -> openAi.complete(query.model, instructions, text, 2000).let {
                preview(text, it.text, it.inputTokens, it.outputTokens)
            }
            Route.OPENROUTER -> router.complete(query.model, instructions, text, 2000).let {
                preview(text, it.text, it.inputTokens, it.outputTokens)
            }
        }
    }

    private fun preview(text: String, answer: String, input: Long?, output: Long?): Preview {
        val facts = json.readTree(answer).path("facts")
        require(facts.isArray && facts.size() <= 3)
        // Veld 0 is hier de samengestelde openbare tekst, geen positie in de export.
        val record = SourceRecord("", "", text, mapOf(0 to text))
        val claims = facts.toList().map { fact ->
            val proposal = json.treeToValue(fact, Proposal::class.java)
            types.classify(EvidenceCheck.assess(record, proposal), proposal)
        }
        return Preview(claims, input, output)
    }
}
