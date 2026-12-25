package nl.vdzon.hkh.zoekproeftuin.ontology.internal.model

internal data class ArchiveType(
    val id: Long, val kind: String, val name: String, val parent: Long?, val aliases: List<String>,
    val definition: String, val status: String, val sources: Long,
    val direction: String?, val inverse: List<String>
)
