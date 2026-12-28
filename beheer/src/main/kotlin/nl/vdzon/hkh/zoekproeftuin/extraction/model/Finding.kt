package nl.vdzon.hkh.zoekproeftuin.extraction.model

import nl.vdzon.hkh.zoekproeftuin.extraction.model.Claim

data class Finding(
    val id: Long, val source: String, val line: Int, val method: String,
    val version: String, val field: String?, val context: String?, val claim: Claim,
)
