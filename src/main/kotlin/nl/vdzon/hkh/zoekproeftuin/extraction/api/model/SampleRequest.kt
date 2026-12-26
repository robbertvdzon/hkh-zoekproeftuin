package nl.vdzon.hkh.zoekproeftuin.extraction.api.model

internal data class SampleRequest(val collection: String, val number: String, val analyze: Boolean = true)
