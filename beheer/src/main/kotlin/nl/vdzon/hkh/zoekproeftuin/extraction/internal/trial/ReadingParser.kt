package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper

@Service
@Profile("trial")
internal class ReadingParser(private val json: ObjectMapper, private val prompts: ReadingPrompts) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun decode(doc: TrialDocument, raw: String): CheckedReading? = try {
        val root = json.readTree(raw.trim().removePrefix("```json").removeSuffix("```"))
        val node = if (root.isArray) root.toList().single() else root
        val result = json.treeToValue(node, Reading::class.java)
        require(result.id == doc.id)
        Evidence(doc.fields).check(result, prompts.codes)
    } catch (e: RuntimeException) {
        log.warn("stap=antwoord_controleren fout={}", e.javaClass.simpleName)
        null
    }
}
