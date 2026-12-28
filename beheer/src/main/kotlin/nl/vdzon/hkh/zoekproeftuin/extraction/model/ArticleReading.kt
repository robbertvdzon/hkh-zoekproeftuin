package nl.vdzon.hkh.zoekproeftuin.extraction.model

/** Afgeleid hulpmiddel bij de bronselectie. Tokens gelden voor deze versie, null bij onbekend verbruik. */
data class ArticleReading(
    val version: Long, val summary: String, val proposals: List<Claim>,
    val model: String, val inputTokens: Long?, val outputTokens: Long?, val reusedFrom: Long?
)
