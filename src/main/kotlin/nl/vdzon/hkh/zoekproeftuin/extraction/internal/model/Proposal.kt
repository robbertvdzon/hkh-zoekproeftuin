package nl.vdzon.hkh.zoekproeftuin.extraction.internal.model

internal data class Proposal(
    val subject: String, val relation: String, val objectValue: String,
    val year: Int?, val certainty: String, val evidence: String,
)
