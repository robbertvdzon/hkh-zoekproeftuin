package nl.vdzon.hkh.zoekproeftuin.source.model

data class TextHit(
    val documentId: Long,
    val score: Double,
    val matches: String,
    val matchedTerms: Int = 0
)
