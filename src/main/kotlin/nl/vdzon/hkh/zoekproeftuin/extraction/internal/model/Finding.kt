package nl.vdzon.hkh.zoekproeftuin.extraction.internal.model

import nl.vdzon.hkh.zoekproeftuin.extraction.model.Claim

internal data class Finding(
    val id: Long, val source: String, val line: Int, val method: String,
    val version: String, val field: String?, val context: String?, val claim: Claim,
)
