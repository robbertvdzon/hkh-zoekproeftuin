package nl.vdzon.hkh.zoekproeftuin.source.internal

import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource

// Zelfde nulgebaseerde kolommen als in proef 04. Geen koptekst als mogelijk bewijs.
internal fun publicText(collection: String, line: String): String? {
    val fields = publicColumns(collection) ?: return null
    val row = line.split('\t')
    if (row.getOrNull(21)?.matches(Regex("[1-9][0-9]{3,4}")) != true) return null
    val text = fields.mapNotNull(row::getOrNull).map(::clean).filter(String::isNotEmpty).joinToString("\n")
    return text.takeIf { it.isNotBlank() && !Regex("(?i)@|https?://|www\\.").containsMatchIn(it) }
}

private fun publicColumns(collection: String) = when (collection) {
        "archief" -> listOf(3,5,6,7,8,9,25)
        "artikelen" -> listOf(5,6,7,8)
        "beeldbank" -> listOf(5,6,7,8,12,14)
        "bidprent" -> listOf(6,8,22,23)
        "library" -> listOf(5,6,7,8,9)
        "objecten" -> listOf(5,6,7,8,9)
        "transcripties" -> listOf(3,4,5,6,7,8)
        else -> null
}

private fun clean(value: String) = value.replace(Regex("(?i)<br\\s*/?>"), " ").trim()

/** Titels en beschrijvingen zijn vrije tekst. Bidprentjes bevatten hier alleen plaatsen en datums. */
internal fun splitSource(id: String, collection: String, header: String, line: String): PublicSource {
    val columns = requireNotNull(publicColumns(collection))
    val names = header.split('\t')
    val values = line.split('\t')
    val free = mutableListOf<String>()
    val fixed = linkedMapOf<String, String>()
    for (index in columns) {
        val value = clean(values.getOrNull(index).orEmpty())
        if (value.isBlank()) continue
        if (collection != "bidprent" && index in 5..6) free.add(value)
        else fixed[names[index]] = value
    }
    val localColumns = when (collection) {
        "bidprent" -> listOf(5, 7, 11, 28)
        "artikelen" -> listOf(22, 24)
        "beeldbank" -> listOf(13)
        "library" -> listOf(22)
        else -> emptyList()
    }
    val localFields = localColumns.mapNotNull { index ->
        val key = names.getOrNull(index) ?: return@mapNotNull null
        val value = clean(values.getOrNull(index).orEmpty())
        if (value.isBlank()) null else key to value
    }.toMap()
    return PublicSource(id, free.joinToString("\n"), fixed, collection, localFields)
}
