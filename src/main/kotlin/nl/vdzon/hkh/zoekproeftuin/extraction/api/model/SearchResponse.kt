package nl.vdzon.hkh.zoekproeftuin.extraction.api.model

internal data class SearchResponse(val results: List<ClaimResponse>, val more: Boolean)
