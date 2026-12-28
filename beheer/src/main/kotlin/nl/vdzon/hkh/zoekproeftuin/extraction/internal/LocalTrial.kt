package nl.vdzon.hkh.zoekproeftuin.extraction.internal

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ClaimStore
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.Proposal
import nl.vdzon.hkh.zoekproeftuin.source.Archive
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceRecord
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

/** Twee prompts op dezelfde twaalf beschrijvingen. Een onderbroken proef kan verder. */
@Component
internal class LocalTrial(
    private val archive: Archive,
    private val client: LlmClient,
    private val store: ClaimStore,
    private val json: ObjectMapper,
) {
    private val method = "ollama/" + LocalLlmClient.MODEL
    private val log = LoggerFactory.getLogger(javaClass)

    @Synchronized
    fun analyzeSample(): Int {
        var analyzed = 0
        val records = archive.articleSample()
        check(records.isNotEmpty()) { "Importeer eerst de artikelen" }
        for (version in listOf("claims-1", "claims-2")) {
            val prompt = javaClass.getResource("/prompts/$version.txt")!!.readText()
            for ((index, record) in records.withIndex()) {
                if (store.exists(record.id, method, version)) continue
                val count = analyze(record, prompt, version)
                analyzed++
                log.info("proef={} volgnummer={} aantal={}", version, index + 1, count)
            }
        }
        return analyzed
    }

    private fun analyze(record: SourceRecord, prompt: String, version: String): Int {
        val description = record.fields.getValue(6)
        val result = client.extract(prompt, description)
        val facts = json.readTree(result.path("response").asString()).path("facts")
        require(facts.isArray && facts.size() <= 3)
        // Zoek bewijs alleen in de kolom die het model heeft gelezen.
        val input = record.copy(fields = mapOf(6 to description))
        val claims = facts.toList().map {
            EvidenceCheck.assess(input, json.treeToValue(it, Proposal::class.java))
        }
        store.save(record.id, method, version, result.toString(), claims)
        return claims.size
    }
}
