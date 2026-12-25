package nl.vdzon.hkh.zoekproeftuin.ontology.internal.model

internal data class Decision(
    val id: Long, val action: String, val reason: String, val target: Long? = null, val name: String? = null
)
