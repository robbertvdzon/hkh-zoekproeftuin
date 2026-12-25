package nl.vdzon.hkh.zoekproeftuin.source.internal

import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource
import nl.vdzon.hkh.zoekproeftuin.source.PublicSources
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
internal class PublicSourceReader(private val db: JdbcTemplate) : PublicSources {
    override fun titles(ids: Set<String>): Map<String,String> {
        if (ids.isEmpty()) return emptyMap()
        val params = ids.joinToString(",") { "?" }
        val sql = "select id,title from source_record where id in ($params)"
        return db.query(sql,{ row,_ -> row.getString(1) to row.getString(2) },*ids.toTypedArray()).toMap()
    }

    override fun eligibleIds(excluded: Set<String>): Map<String,List<String>> {
        val sql = "select id,collection,raw_line from source_record where described order by collection,line_number"
        val result = linkedMapOf<String,MutableList<String>>()
        db.query(sql, org.springframework.jdbc.core.RowCallbackHandler { row ->
            val id = row.getString(1)
            val collection = row.getString(2)
            if (id !in excluded && publicText(collection,row.getString(3))!=null) {
                result.getOrPut(collection) { mutableListOf() }.add(id)
            }
        })
        return result
    }

    override fun findPublicText(id: String, separateFields: Boolean): PublicSource? {
        val sql = "select collection,raw_line,header from source_record where id=? and described"
        return db.query(sql, { row, _ ->
            val collection = row.getString(1)
            val line = row.getString(2)
            publicText(collection, line)?.let { text ->
                if (separateFields) splitSource(id, collection, row.getString(3), line)
                else PublicSource(id, text)
            }
        }, id).singleOrNull()
    }
}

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
