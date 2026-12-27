package nl.vdzon.hkh.zoekproeftuin.source.internal

import nl.vdzon.hkh.zoekproeftuin.source.internal.model.ExportLine
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper
import java.nio.file.*

@Service
@Profile("trial")
internal class SelectionFiles(
    @Value("\${hkh.full.sources:zcbs-archief}") archive: String,
    @Value("\${hkh.trial.sources:zcbs-proeftuin}") trial: String,
    private val documents: nl.vdzon.hkh.zoekproeftuin.source.internal.database.TrialDocumentRepository,
    private val json: ObjectMapper
) {
    private val full = ZcbsFiles(archive)
    private val sample = ZcbsFiles(trial)
    private val root = Path.of(trial)
    private val charset = charset("windows-1252")

    init { require(Path.of(archive).toAbsolutePath().normalize() != root.toAbsolutePath().normalize()) }

    private fun ExportLine.number() = raw.split('\t', limit = 4)[2]

    fun selected(): Map<String, Long?> {
        val ids = documents.imported()
        return ExportLayout.entries.flatMap { layout ->
            sample.latestRows(layout).second.map { layout.collection + "/" + it.number() }
        }.associateWith { ids[it] }
    }

    fun counts() = ExportLayout.entries.map { layout ->
        val rows = full.latestRows(layout).second
        mapOf("name" to layout.collection, "total" to rows.size,
            "updates" to rows.count { it.origin == "updates.txt" },
            "selected" to sample.latestRows(layout).second.size)
    }

    fun list(layout: ExportLayout, query: String, offset: Int) : Map<String,Any> {
        require(offset >= 0 && query.length <= 200)
        val selected = sample.latestRows(layout).second.map { it.number() }.toSet()
        val rows = full.latestRows(layout).second.filter {
            query.isBlank() || it.number().contains(query) || layout.parse(it.raw).text.contains(query,true)
        }
        val page = rows.drop(offset).take(25).map {
            mapOf("number" to it.number(), "title" to layout.parse(it.raw).title,
                "file" to it.origin, "line" to it.line, "selected" to (it.number() in selected))
        }
        return mapOf("total" to rows.size,"rows" to page)
    }

    fun preview(layout: ExportLayout, number: String) = requireNotNull(full.read(layout,number))

    /** Kopieer de winnende rij naar de lokale updates en behoud de originele OCR-bytes.
     * De rij wordt als laatste zichtbaar. Herhalen voegt nooit een tweede exemplaar toe. */
    @Synchronized
    fun add(layout: ExportLayout, number: String): Boolean {
        require(number.matches(Regex("[0-9]{1,32}")))
        val source = preview(layout,number)
        val (header, rows) = sample.latestRows(layout,number)
        require(header == source.header)
        if (rows.isNotEmpty()) return false
        val folder = root.resolve(layout.collection)
        val updates = folder.resolve("updates.txt")
        val previous = if (Files.exists(updates)) Files.readAllBytes(updates) else byteArrayOf()
        val separator = if (previous.isEmpty() || previous.last().toInt() == 10) "" else "\r\n"
        val manifest = root.resolve("selectie.json")
        val keys = json.readTree(manifest.toFile()).toList().map { row -> row.toList().map { it.asString() } }
        val key = listOf(layout.collection,number)
        val ocr = folder.resolve("ocr").resolve("$number.txt")
        if (source.ocr != null) {
            Files.createDirectories(ocr.parent)
            replace(ocr,source.ocr.toByteArray(charset(requireNotNull(source.ocrEncoding))))
        } else check(Files.notExists(ocr))
        if (key !in keys) replace(manifest,json.writeValueAsBytes(keys + listOf(key)))
        replace(updates,previous + (separator + source.rawLine + "\r\n").toByteArray(charset))
        return true
    }

    private fun replace(path: Path, bytes: ByteArray) {
        val temp = Files.createTempFile(path.parent,".hkh-", ".tmp")
        try {
            Files.write(temp, bytes)
            Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)
        } finally { Files.deleteIfExists(temp) }
    }
}
