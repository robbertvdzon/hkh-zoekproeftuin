package nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model

/** Nul betekent stoppen. Een herstelgroep verwerkt precies één document. */
internal data class Batch(
    val limit: Int = 0,
    val collection: String? = null,
    val retry: Boolean = false,
    val stop: String? = null
)
