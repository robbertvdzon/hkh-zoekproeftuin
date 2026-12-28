package nl.vdzon.hkh.zoekproeftuin.extraction.model

data class ClaimQuery(val text: String, val state: String = "", val method: String = "", val offset: Int = 0)
