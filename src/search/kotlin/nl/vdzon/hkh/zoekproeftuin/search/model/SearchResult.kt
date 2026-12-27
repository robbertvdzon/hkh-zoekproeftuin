package nl.vdzon.hkh.zoekproeftuin.search.model

data class SearchQuery(val text: String)

data class SearchResult(
    val terms: List<String>,
    val rankings: List<Ranking>,
    val documents: Map<Long, DocumentInfo>,
    val durationMs: Long,
    val selectedIds: List<Long>?,
    val vectorCostUsd: java.math.BigDecimal? = java.math.BigDecimal.ZERO
)

data class Ranking(
    val method: String,
    val hits: List<Hit>,
    val durationMs: Long = 0,
    val issue: String? = null
)

data class Hit(
    val documentId: Long,
    val score: Double,
    val reason: String,
    val passage: String = "",
    val nodeId: Long? = null,
    val contributions: List<Contribution> = emptyList(),
    val relatedDocumentIds: List<Long> = emptyList(),
    val candidateDocumentIds: List<Long> = emptyList(),
    val matchedTerms: Int = 0
)

data class Contribution(val method: String, val rank: Int, val score: Double, val points: Double)

data class DocumentInfo(
    val collection: String, val number: String, val title: String,
    val claims: List<String>, val stories: List<String>, val snippet: String,
    /** Per viercijferige zoekterm de openbare velden waarin hij buiten langere getallen voorkomt.
     * Een lege lijst betekent dat de cijfers ontbreken. De vindplaats bewijst geen gebeurtenisdatum. */
    val yearFields: Map<String, List<String>>
)
