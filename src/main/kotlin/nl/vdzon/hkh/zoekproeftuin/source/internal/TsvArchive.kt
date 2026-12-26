package nl.vdzon.hkh.zoekproeftuin.source.internal

import java.nio.file.Files
import java.nio.file.Path
import nl.vdzon.hkh.zoekproeftuin.source.Archive
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.SourceRepository
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.model.ExportRow
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceRecord
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
internal class TsvArchive(private val repository: SourceRepository) : Archive {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun importDirectory(directory: Path) =
        ExportLayout.entries.flatMap { readCollection(directory, it) }

    override fun articleSample() = repository.articleSample()

    private fun readCollection(directory: Path, layout: ExportLayout): List<SourceRecord> {
        val path = directory.resolve("${layout.collection}.txt")
        val lines = Files.readAllLines(path, charset("windows-1252"))
        val header = lines.first()
        layout.checkHeader(header)
        val records = lines.drop(1).map(layout::parse)
        require(records.isNotEmpty() && records.distinctBy { it.id }.size == records.size)
        val rows = records.mapIndexed { index, record ->
            ExportRow(record.id, layout.collection, record.id.substringAfter('/'), index + 2,
                header, lines[index + 1], record.title, described(record), record.text)
        }
        repository.saveSnapshot(layout.collection, rows)
        val selected = records.filter(::described)
        log.info("collectie={} rijen={} beschreven={}", layout.collection, rows.size, selected.size)
        return selected
    }

    private fun described(record: SourceRecord) =
        record.title.isNotBlank() && !record.title.startsWith("Een nog niet beschreven record")

}
