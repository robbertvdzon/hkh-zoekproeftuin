package nl.vdzon.hkh.zoekproeftuin.extraction.internal

import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ClaimStore
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.Proposal
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceRecord
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

/** Hergebruik alleen een analyse waarvan de leesversie nog exact dezelfde SHA-256 heeft. */
@Component
internal class CachedAnalyses(private val json: ObjectMapper, private val store: ClaimStore) {
    fun importFile(file: Path, sources: Map<String, SourceRecord>) {
        Files.newBufferedReader(file).useLines { lines ->
            lines.forEach { importAnalysis(it, sources) }
        }
    }

    private fun importAnalysis(line: String, sources: Map<String, SourceRecord>) {
        val data = json.readTree(line)
        val source = requireNotNull(sources[data.path("document_id").asString()])
        val outcome = data.path("outcome")
        require(outcome.path("documentId").asString() == source.id)
        require(data.path("content_hash").asString() == digest(source.text)) { "Afwijkende brontekst" }
        val facts = outcome.path("analysis").path("facts")
        require(facts.isArray)
        val claims = facts.toList().map { EvidenceCheck.assess(source, json.treeToValue(it, Proposal::class.java)) }
        val method = data.path("provider").asString() + "/" + data.path("model").asString()
        val version = data.path("prompt_version").asString() + "/" + data.path("mode").asString() + "/check-1"
        store.save(source.id, method, version, line, claims)
    }

    private fun digest(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
        return HexFormat.of().formatHex(bytes)
    }
}
