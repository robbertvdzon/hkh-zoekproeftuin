package nl.vdzon.hkh.zoekproeftuin.source.internal

import nl.vdzon.hkh.zoekproeftuin.source.PublicSource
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

    override fun findPublicText(id: String): PublicSource? {
        val sql = "select collection,raw_line from source_record where id=? and described"
        return db.query(sql, { row, _ ->
            publicText(row.getString(1), row.getString(2))?.let { PublicSource(id, it) }
        }, id).singleOrNull()
    }
}

// Zelfde nulgebaseerde kolommen als in proef 04. Geen koptekst als mogelijk bewijs.
internal fun publicText(collection: String, line: String): String? {
    val fields = when (collection) {
        "archief" -> listOf(3,5,6,7,8,9,25)
        "artikelen" -> listOf(5,6,7,8)
        "beeldbank" -> listOf(5,6,7,8,12,14)
        "bidprent" -> listOf(6,8,22,23)
        "library" -> listOf(5,6,7,8,9)
        "objecten" -> listOf(5,6,7,8,9)
        "transcripties" -> listOf(3,4,5,6,7,8)
        else -> return null
    }
    val row = line.split('\t')
    if (row.getOrNull(21)?.matches(Regex("[1-9][0-9]{3,4}")) != true) return null
    val text = fields.mapNotNull(row::getOrNull).map { it.replace(Regex("(?i)<br\\s*/?>"), " ").trim() }
        .filter(String::isNotEmpty).joinToString("\n")
    return text.takeIf { it.isNotBlank() && !Regex("(?i)@|https?://|www\\.").containsMatchIn(it) }
}
