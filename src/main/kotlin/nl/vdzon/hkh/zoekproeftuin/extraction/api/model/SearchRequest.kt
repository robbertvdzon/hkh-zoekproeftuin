package nl.vdzon.hkh.zoekproeftuin.extraction.api.model

internal data class SearchRequest(val text: String, val state: String, val method: String, val offset: Int)
