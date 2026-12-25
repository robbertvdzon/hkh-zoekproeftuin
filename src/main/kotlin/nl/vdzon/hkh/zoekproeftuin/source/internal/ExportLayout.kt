package nl.vdzon.hkh.zoekproeftuin.source.internal

import nl.vdzon.hkh.zoekproeftuin.source.model.SourceRecord

/** Dezelfde leesvelden als module 3. Beheervelden blijven buiten de modelinvoer. */
internal enum class ExportLayout(val key: String, val titleIndex: Int, vararg val details: Int) {
    ARCHIEF("2:Documentnummer", 5, 3, 4, 6, 7, 9, 24, 25, 26),
    ARTIKELEN("2:Artikelnummer", 5, 3, 4, 6, 7, 23, 24),
    BEELDBANK("2:Object nr.", 5, 6, 7, 12, 13, 14, 24),
    BIDPRENT("2:Volgnummer", 5, 3, 4, 6, 8, 9, 11, 28, 23, 24, 26),
    LIBRARY("2:Boeknummer", 5, 3, 6, 7, 9),
    OBJECTEN("2:Objectnummer", 5, 3, 4, 6, 7, 9),
    TRANSCRIPTIES("2:Transcriptie nr.", 5, 3, 6, 7, 8, 17, 31);

    val collection = name.lowercase()
    private val lineBreak = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)

    fun checkHeader(header: String) {
        val fields = header.split('\t')
        require(fields.size == 35 && fields[2] == key) { "Onverwachte indeling in $collection" }
        if (this == BIDPRENT) {
            require(fields[8] == "8:Geboren op" && fields[22] == "22:Overleden op")
        }
    }

    fun parse(line: String): SourceRecord {
        val row = line.split('\t')
        require(row.size == 35 && row[2].isNotBlank()) { "Ongeldige rij in $collection" }
        fun clean(index: Int) = row[index].replace(lineBreak, " ").trim()
        val titleFields = if (this == BIDPRENT) listOf(7, 5) else listOf(titleIndex)
        val title = titleFields.map(::clean).filter(String::isNotEmpty).joinToString(" ")
        val text = (listOf(title) + details.map(::clean)).filter(String::isNotEmpty).joinToString("\n")
        val date = when (this) {
            BIDPRENT -> 22
            TRANSCRIPTIES -> 4
            else -> 8
        }
        val fields = (titleFields + details.toList() + date).associateWith { row[it] }
        return SourceRecord("$collection/${row[2].trim()}", title, text, fields)
    }
}
