package nl.vdzon.hkh.zoekproeftuin.source.internal

import nl.vdzon.hkh.zoekproeftuin.source.Archive
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceRecord
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.nio.file.Files
import java.nio.file.Path

@Service
internal class TsvArchive(private val jdbc: JdbcTemplate) : Archive {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun importDirectory(directory: Path) =
        ExportLayout.entries.flatMap { readCollection(directory, it) }

    override fun articleSample(): List<SourceRecord> = jdbc.query("""
        SELECT raw_line FROM source_record
        WHERE collection='artikelen' AND described
          AND length(split_part(raw_line,chr(9),7)) BETWEEN 180 AND 1300
        ORDER BY line_number LIMIT 12
    """) { row, _ -> ExportLayout.ARTIKELEN.parse(row.getString(1)) }

    private fun readCollection(directory: Path, layout: ExportLayout): List<SourceRecord> {
        val path = directory.resolve("${layout.collection}.txt")
        val lines = Files.readAllLines(path, charset("windows-1252"))
        val header = lines.first()
        layout.checkHeader(header)
        val records = lines.drop(1).map(layout::parse)
        require(records.isNotEmpty() && records.distinctBy { it.id }.size == records.size)
        val rows = records.mapIndexed { index, record ->
            arrayOf<Any>(record.id, layout.collection, record.id.substringAfter('/'), index + 2,
                header, lines[index + 1], record.title, described(record), record.text)
        }
        rows.chunked(500).forEach { jdbc.batchUpdate(INSERT, it) }
        checkSnapshot(layout.collection, rows)
        val selected = records.filter(::described)
        log.info("collectie={} rijen={} beschreven={}", layout.collection, rows.size, selected.size)
        return selected
    }

    private fun described(record: SourceRecord) =
        record.title.isNotBlank() && !record.title.startsWith("Een nog niet beschreven record")

    // Een gewijzigde export vraagt een expliciete versie, geen stil overschrijven.
    private fun checkSnapshot(collection: String, rows: List<Array<Any>>) {
        val saved = jdbc.queryForList("SELECT id,collection,number,line_number,header,raw_line,title,described,document_text FROM source_record WHERE collection=? ORDER BY line_number", collection)
        check(saved.size == rows.size && saved.indices.all { i ->
            saved[i].values.toList() == rows[i].toList()
        }) { "Bronversie verschilt in $collection" }
    }

    private companion object {
        const val INSERT = """
            INSERT INTO source_record(id,collection,number,line_number,header,raw_line,title,described,document_text)
            VALUES (?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO NOTHING
        """
    }
}
