package nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model

internal data class CollectionStatus(val processed: Int, val total: Int, val review: Int = 0) {
    fun pending() = total - processed - review
}
internal data class Progress(
    val state: String, val processed: Int, val total: Int, val failed: Int,
    val collections: Map<String,CollectionStatus>, val issue: String?
)
