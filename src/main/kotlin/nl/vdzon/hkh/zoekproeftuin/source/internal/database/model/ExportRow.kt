package nl.vdzon.hkh.zoekproeftuin.source.internal.database.model

internal data class ExportRow(
    val id: String, val collection: String, val number: String, val line: Int,
    val header: String, val raw: String, val title: String, val described: Boolean, val text: String
)
