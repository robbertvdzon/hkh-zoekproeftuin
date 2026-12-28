package nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.model

import nl.vdzon.hkh.zoekproeftuin.extraction.model.Claim

internal data class ClaimRow(val id: Long, val source: String, val method: String, val version: String, val claim: Claim)
