package nl.vdzon.hkh.zoekproeftuin.source.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.source.internal.ExportLayout
import nl.vdzon.hkh.zoekproeftuin.source.internal.TrialColumns
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.TrialDocumentRepository
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.model.TrialImport
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceVersion
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.model.LatestDocument
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
@Profile("trial")
internal class PostgresTrialDocuments(
    private val db: JdbcTemplate,
    observer: nl.vdzon.hkh.zoekproeftuin.inspection.QueryObserver? = null,
    private val events: org.springframework.context.ApplicationEventPublisher? = null
) : TrialDocumentRepository,
    nl.vdzon.hkh.zoekproeftuin.source.internal.database.PublicDocumentRepository by PostgresPublicDocuments(db, observer) {
    override fun imported() = db.query("""
        select r.collection,r.number,max(d.id) from source.record r
        join source.document d on d.record_id=r.id group by r.collection,r.number
    """) { row, _ -> row.getString(1) + "/" + row.getString(2) to row.getLong(3) }.toMap()

    @Transactional
    override fun store(source: SourceVersion): TrialImport {
        val record = lockRecord(source)
        val previous = latestVersion(record)
        previous?.reuse(source)?.let { return it }
        val version = (previous?.version ?: 0) + 1
        val id = append(record, version, source)
        events?.publishEvent(nl.vdzon.hkh.zoekproeftuin.source.model.SourceImported())
        return TrialImport(id, true)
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

    private fun latestVersion(record: Long): LatestDocument? = db.query("""
        SELECT id, version, modified, metadata_hash, ocr_hash, ocr ~ '[^[:space:]]' AS has_ocr
        FROM source.document WHERE record_id=? ORDER BY version DESC LIMIT 1
    """, { row, _ ->
        LatestDocument(row.getLong("id"), row.getInt("version"), row.getString("modified").orEmpty(),
            row.getString("metadata_hash"), row.getString("ocr_hash"), row.getBoolean("has_ocr"))
    }, record).singleOrNull()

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
