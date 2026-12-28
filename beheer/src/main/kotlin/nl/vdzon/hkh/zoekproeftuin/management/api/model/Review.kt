package nl.vdzon.hkh.zoekproeftuin.management.api.model

internal data class Review(
    val run: Long, val subject: String, val claim: Long? = null, val verdict: String, val note: String = ""
)
