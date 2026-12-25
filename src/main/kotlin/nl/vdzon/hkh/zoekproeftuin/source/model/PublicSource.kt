package nl.vdzon.hkh.zoekproeftuin.source.model

/** Eén geselecteerde archiefbron zonder beheervelden. Het id blijft lokaal. */
data class PublicSource(
    val id: String,
    val text: String,
    val fields: Map<String, String> = emptyMap(),
    val collection: String = "",
    val localFields: Map<String, String> = emptyMap()
)
