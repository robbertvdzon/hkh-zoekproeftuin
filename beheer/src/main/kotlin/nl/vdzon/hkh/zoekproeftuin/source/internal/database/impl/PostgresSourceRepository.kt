package nl.vdzon.hkh.zoekproeftuin.source.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.source.internal.*
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.SourceRepository
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.model.ExportRow
import nl.vdzon.hkh.zoekproeftuin.source.model.*
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
internal class PostgresSourceRepository(private val db: JdbcTemplate) : SourceRepository {
    override fun search(query: SourceQuery): List<SourceHit> {
        require(query.offset >= 0 && query.limit in 1..100)
        return db.query("""
            SELECT id,title FROM source.source_record
            WHERE described AND (?='' OR collection=?)
              AND strpos(lower(id || ' ' || document_text),lower(?)) > 0
            ORDER BY id LIMIT ? OFFSET ?
        """, { row, _ -> SourceHit(row.getString(1), row.getString(2)) },
            query.collection, query.collection, query.text, query.limit, query.offset)
    }

    override fun contexts(ids: Set<String>): Map<String, SourceContext> {
        if (ids.isEmpty()) return emptyMap()
        val params = ids.joinToString(",") { "?" }
        return db.query("""
            SELECT id,line_number,header,raw_line,document_text,collection FROM source.source_record WHERE id IN ($params)
        """, { row, _ ->
            val record = ExportLayout.valueOf(row.getString("collection").uppercase()).parse(row.getString(4))
            row.getString(1) to SourceContext(row.getInt(2), row.getString(3).split('\t'), record.fields, row.getString(5))
        }, *ids.toTypedArray()).toMap()
    }

    override fun titles(ids: Set<String>): Map<String,String> {
        if (ids.isEmpty()) return emptyMap()
        val params = ids.joinToString(",") { "?" }
        val sql = "select id,title from source.source_record where id in ($params)"
        return db.query(sql,{ row,_ -> row.getString(1) to row.getString(2) },*ids.toTypedArray()).toMap()
    }

    override fun eligibleIds(excluded: Set<String>): Map<String,List<String>> {
        val sql = "select id,collection,raw_line from source.source_record where described order by collection,line_number"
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
        val sql = "select collection,raw_line,header from source.source_record where id=? and described"
        return db.query(sql, { row, _ ->
            val collection = row.getString(1)
            val line = row.getString(2)
            publicText(collection, line)?.let { text ->
                if (separateFields) splitSource(id, collection, row.getString(3), line)
                else PublicSource(id, text)
            }
        }, id).singleOrNull()
    }

    override fun articleSample(): List<SourceRecord> = db.query("""
        SELECT raw_line FROM source.source_record
        WHERE collection='artikelen' AND described
          AND length(split_part(raw_line,chr(9),7)) BETWEEN 180 AND 1300
        ORDER BY line_number LIMIT 12
    """) { row, _ -> ExportLayout.ARTIKELEN.parse(row.getString(1)) }

    override fun saveSnapshot(collection: String, rows: List<ExportRow>) {
        val values = rows.map { row ->
            arrayOf<Any>(row.id, row.collection, row.number, row.line, row.header, row.raw,
                row.title, row.described, row.text)
        }
        values.chunked(500).forEach { db.batchUpdate(INSERT, it) }
        checkSnapshot(collection, rows)
    }

    // Een gewijzigde export vraagt een expliciete versie, geen stil overschrijven.
    private fun checkSnapshot(collection: String, rows: List<ExportRow>) {
        val saved = db.query("""
            SELECT id,collection,number,line_number,header,raw_line,title,described,document_text
            FROM source.source_record WHERE collection=? ORDER BY line_number
        """, { row, _ ->
            ExportRow(row.getString("id"), row.getString("collection"), row.getString("number"),
                row.getInt("line_number"), row.getString("header"), row.getString("raw_line"),
                row.getString("title"), row.getBoolean("described"), row.getString("document_text"))
        }, collection)
        check(saved == rows) { "Bronversie verschilt in $collection" }
    }

    private companion object {
        const val INSERT = """
            INSERT INTO source.source_record(id,collection,number,line_number,header,raw_line,title,described,document_text)
            VALUES (?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO NOTHING
        """
    }
}
