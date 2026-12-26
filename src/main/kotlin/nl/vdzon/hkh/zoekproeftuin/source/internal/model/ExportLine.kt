package nl.vdzon.hkh.zoekproeftuin.source.internal.model

internal data class ExportLine(val origin: String, val line: Int, val raw: String) {
    val modified get() = raw.split('\t')[34].substringBefore('|')
}
