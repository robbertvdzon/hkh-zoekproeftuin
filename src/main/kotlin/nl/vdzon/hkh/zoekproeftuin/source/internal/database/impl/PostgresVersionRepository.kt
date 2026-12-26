package nl.vdzon.hkh.zoekproeftuin.source.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.source.internal.database.VersionRepository
import nl.vdzon.hkh.zoekproeftuin.source.model.*
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository

@Repository
internal class PostgresVersionRepository(private val db: JdbcTemplate) : VersionRepository {
    private val reader = RowMapper { row, _ ->
        SourceVersion(
            row.getLong("id"), row.getString("collection"), row.getString("number"),
            row.getString("origin"), row.getInt("line_number"), row.getString("header"),
            row.getString("raw_line"), row.getString("metadata_sha256"), row.getString("ocr_text"),
            row.getString("ocr_encoding"), row.getString("ocr_sha256")
        )
    }

    override fun lock(collection: String, number: String) {
        db.queryForList("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", "zcbs/$collection/$number")
    }

    override fun latest(collection: String, number: String) = db.query("""
        SELECT * FROM source.zcbs_version
        WHERE collection=? AND number=? ORDER BY id DESC LIMIT 1
    """, reader, collection, number).singleOrNull()

    override fun read(id: Long) =
        db.query("SELECT * FROM source.zcbs_version WHERE id=?", reader, id).singleOrNull()

    override fun append(version: SourceVersion) = with(version) {
        db.query("""
            INSERT INTO source.zcbs_version
                (collection, number, origin, line_number, header, raw_line, metadata_sha256,
                 ocr_text, ocr_encoding, ocr_sha256)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING *
        """, reader, collection, number, origin, line, header, rawLine, metadataSha256,
            ocr, ocrEncoding, ocrSha256).single()
    }

    override fun search(query: SourceQuery): List<SourceHit> {
        require(query.limit in 1..100 && query.offset >= 0)
        return db.query("""
            WITH latest AS (
                SELECT DISTINCT ON (collection, number) collection, number, raw_line, ocr_text
                FROM source.zcbs_version WHERE (?='' OR collection=?)
                ORDER BY collection, number, id DESC
            )
            SELECT collection, raw_line FROM latest
            WHERE strpos(lower(concat_ws(' ', raw_line, ocr_text)), lower(?)) > 0
            ORDER BY collection, number LIMIT ? OFFSET ?
        """, { row, _ ->
            val record = nl.vdzon.hkh.zoekproeftuin.source.internal.ExportLayout.valueOf(row.getString(1).uppercase()).parse(row.getString(2))
            SourceHit(record.id, record.title)
        }, query.collection, query.collection, query.text, query.limit, query.offset)
    }
}
