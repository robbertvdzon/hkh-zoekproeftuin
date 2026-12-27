package nl.vdzon.hkh.zoekproeftuin.source.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.source.internal.ExportLayout
import nl.vdzon.hkh.zoekproeftuin.source.internal.TrialColumns
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.TrialDocumentRepository
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.model.TrialImport
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceVersion
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
@Profile("trial")
internal class PostgresTrialDocuments(
    private val db: JdbcTemplate,
    observer: nl.vdzon.hkh.zoekproeftuin.inspection.QueryObserver? = null
) : TrialDocumentRepository,
    nl.vdzon.hkh.zoekproeftuin.source.internal.database.PublicDocumentRepository by PostgresPublicDocuments(db, observer) {
    override fun imported() = db.query("""
        select r.collection,r.number,max(d.id) from source.record r
        join source.document d on d.record_id=r.id group by r.collection,r.number
    """) { row, _ -> row.getString(1) + "/" + row.getString(2) to row.getLong(3) }.toMap()

    @Transactional
    override fun store(source: SourceVersion): TrialImport {
        val record = lockRecord(source)
        val version = latestVersion(record)
        if (version > 0) {
            val same = unchangedDocument(record, version, source)
            if (same != null) return TrialImport(same, false)
        }
        return TrialImport(append(record, version + 1, source), true)
    }

    private fun lockRecord(source: SourceVersion): Long {
        db.update("""
            INSERT INTO source.record(collection, number) VALUES (?, ?)
            ON CONFLICT (collection, number) DO NOTHING
        """, source.collection, source.number)
        return db.queryForObject("""
            SELECT id FROM source.record WHERE collection=? AND number=? FOR UPDATE
        """, Long::class.java, source.collection, source.number)!!
    }

    private fun latestVersion(record: Long) = db.queryForObject("""
        SELECT coalesce(max(version),0) FROM source.document WHERE record_id=?
    """, Int::class.java, record)!!

    private fun unchangedDocument(record: Long, version: Int, source: SourceVersion) = db.queryForList("""
        SELECT id FROM source.document WHERE record_id=? AND version=?
        AND metadata_hash=? AND ocr_hash IS NOT DISTINCT FROM ?
    """, Long::class.java, record, version, source.metadataSha256, source.ocrSha256).singleOrNull()

    private fun append(record: Long, version: Int, source: SourceVersion): Long {
        val layout = ExportLayout.valueOf(source.collection.uppercase())
        val values = TrialColumns.mapping(layout).entries.associate { (index, column) ->
            column to source.fields[index].ifEmpty { null }
        }
        val fields = linkedMapOf<String, Any?>(
            "record_id" to record, "version" to version, "origin" to source.origin,
            "metadata_hash" to source.metadataSha256, "ocr_hash" to source.ocrSha256,
            "ocr" to source.ocr, "ocr_encoding" to source.ocrEncoding,
            "ocr_path" to source.ocr?.let { "${source.collection}/ocr/${source.number}.txt" },
            "raw_header" to source.header, "raw_line" to source.rawLine
        ) + values
        val columns = fields.keys.joinToString()
        val placeholders = fields.keys.joinToString { "?" }
        val sql = "INSERT INTO source.document ($columns) VALUES ($placeholders) RETURNING id"
        return db.queryForObject(sql, Long::class.java, *fields.values.toTypedArray())!!
    }
}
