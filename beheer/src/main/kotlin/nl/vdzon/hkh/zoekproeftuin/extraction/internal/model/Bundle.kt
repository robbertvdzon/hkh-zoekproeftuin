package nl.vdzon.hkh.zoekproeftuin.extraction.internal.model

/** Verbruik per aanroep, met per bron de validatie en de dekking voor de proef. */
internal data class BundleResult(
    val durationMs: Long, val inputTokens: Long?, val outputTokens: Long?,
    val cachedTokens: Long?, val accepted: List<BundleItem>, val rejected: List<Long>
)

internal data class BundleItem(
    val id: Long, val claims: Int, val complete: Int, val entities: List<String>,
    val summary: String, val compressed: String
)
