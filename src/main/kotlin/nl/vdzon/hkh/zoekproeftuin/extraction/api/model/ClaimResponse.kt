package nl.vdzon.hkh.zoekproeftuin.extraction.api.model

internal data class ClaimResponse(
    val id: Long, val source: String, val line: Int, val method: String, val version: String,
    val subject: String, val relation: String, val value: String, val year: Int?, val certainty: String,
    val status: String, val reason: String, val evidence: String, val field: String?,
    val start: Int?, val context: String?,
)
