package nl.vdzon.hkh.zoekproeftuin.extraction.internal.model

internal data class Reading(
    val id: Long, val summary: String, val compressed: String,
    val entities: List<NamedEntity>, val claims: List<Assertion>, val stories: List<Story> = emptyList()
)
internal data class NamedEntity(
    val key: String, val type: String, val name: String, val quotes: List<String>, val confidence: String = "hoog"
)
internal data class Assertion(
    val type: String, val text: String, val roles: Map<String,String>, val quotes: List<String>,
    val value: String? = null, val time: String? = null, val modality: String = "gesteld",
    val confidence: String = "hoog"
)
internal data class Story(val title: String, val text: String, val quotes: List<String>, val confidence: String = "hoog")
internal data class LocatedQuote(val column_name: String, val start: Int, val end: Int, val quote: String)
internal data class Proof(val passages: List<LocatedQuote>, val status: String)
internal data class CheckedReading(
    val reading: Reading, val proof: Map<List<String>,Proof>, val types: Map<String,String>,
    val claimProof: List<Proof> = reading.claims.map { proof.getValue(it.quotes) }
)
internal data class Attempt(
    val documentId: Long, val model: String, val prompt: String, val input: String, val raw: String?,
    val inputTokens: Long?, val outputTokens: Long?, val duration: Long, val issue: String?, val method: String = "Codex"
)
internal data class CollectionStatus(val processed: Int, val total: Int)
internal data class Progress(
    val state: String, val processed: Int, val total: Int, val failed: Int,
    val collections: Map<String,CollectionStatus>, val issue: String?
)
