package nl.vdzon.hkh.zoekproeftuin.source.internal

import nl.vdzon.hkh.zoekproeftuin.source.internal.model.ExportLine
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceVersion
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat

/** Alleen bekende mappen en numerieke sleutels. De HTTP-client kiest nooit een pad. */
@Component
internal class ZcbsFiles(@Value("\${hkh.zcbs:zcbs-archief}") directory: String) {
    private val root = Path.of(directory)
    private val windows = charset("windows-1252")

    fun read(layout: ExportLayout, number: String): SourceVersion? =
        readSelection(layout, number).singleOrNull()

    /** Scan beide exports één keer. Lees de volledige OCR pas wanneer de rij aan de beurt is. */
    fun readSelection(layout: ExportLayout, number: String? = null): Sequence<SourceVersion> {
        val (header, rows) = latestRows(layout, number)
        return rows.asSequence().map { version(layout, recordNumber(it), header, it) }
    }

    /** Overzicht zonder de OCR van duizenden andere nummers in te lezen. */
    fun latestRows(layout: ExportLayout, number: String? = null): Pair<String, List<ExportLine>> {
        val folder = root.resolve(layout.collection)
        check(Files.isDirectory(folder, NOFOLLOW_LINKS))
        val master = folder.resolve(layout.collection + ".txt")
        check(Files.isRegularFile(master, NOFOLLOW_LINKS))
        val header = Files.newBufferedReader(master, windows).use { checkNotNull(it.readLine()) }
        layout.checkHeader(header)
        val rows = matches(master, number, skipHeader = true)
        check(rows.distinctBy(::recordNumber).size == rows.size) { "Dubbel nummer in de hoofdexport" }
        val updates = matches(folder.resolve("updates.txt"), number, skipHeader = false)
        return header to (rows + updates).groupBy(::recordNumber).values.map { versions ->
            checkNotNull(newest(versions))
        }
    }

    private fun recordNumber(row: ExportLine) = row.raw.split('\t', limit = 4)[2]

    private fun version(layout: ExportLayout, number: String, header: String, row: ExportLine): SourceVersion {
        val ocr = readOcr(root.resolve(layout.collection).resolve("ocr"), number)
        val encoding = ocr?.let(::encodingOf)
        val metadata = (header + "\n" + row.raw).toByteArray(windows)
        return SourceVersion(0, layout.collection, number, row.origin, row.line, header,
            row.raw, digest(metadata), ocr?.let { it.toString(charset(requireNotNull(encoding))) }, encoding,
            ocr?.let(::digest))
    }

    private fun matches(file: Path, number: String?, skipHeader: Boolean): List<ExportLine> {
        if (!skipHeader && Files.notExists(file, NOFOLLOW_LINKS)) return emptyList()
        check(Files.isRegularFile(file, NOFOLLOW_LINKS))
        return Files.newBufferedReader(file, windows).useLines { lines ->
            lines.mapIndexedNotNull { index, raw ->
                if (skipHeader && index == 0 || raw.isBlank()) return@mapIndexedNotNull null
                val fields = raw.split('\t', limit = 4)
                check(fields.size == 4) { "Onleesbare exportregel" }
                if (number != null && fields[2] != number) return@mapIndexedNotNull null
                check(fields[2].matches(Regex("[0-9]{1,32}"))) { "Ongeldige bronsleutel" }
                check(raw.count { it == '\t' } == 34 && '\u0000' !in raw)
                ExportLine(file.fileName.toString(), index + 1, raw)
            }.toList()
        }
    }

    /** Kolom 34 bevat jjmmdd-uu:mm. Bij gelijke tijd wint de laatste regel in updates. */
    private fun newest(rows: List<ExportLine>): ExportLine? {
        val timestamp = Regex("[0-9]{6}-[0-9]{2}:[0-9]{2}")
        check(rows.all { timestamp.matches(it.modified) }) { "Ongeldig wijzigingstijdstip" }
        return rows.reduceOrNull { best, next -> if (next.modified >= best.modified) next else best }
    }

    private fun readOcr(folder: Path, number: String): ByteArray? {
        if (Files.notExists(folder, NOFOLLOW_LINKS)) return null
        check(Files.isDirectory(folder, NOFOLLOW_LINKS))
        val file = folder.resolve("$number.txt")
        if (Files.notExists(file, NOFOLLOW_LINKS)) return null
        check(Files.isRegularFile(file, NOFOLLOW_LINKS))
        return Files.readAllBytes(file).also { check(0.toByte() !in it) }
    }

    private fun encodingOf(bytes: ByteArray): String = try {
        bytes.decodeToString(throwOnInvalidSequence = true)
        "UTF-8"
    } catch (_: java.nio.charset.CharacterCodingException) {
        windows.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes))
        windows.name()
    }

    private fun digest(bytes: ByteArray): String =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
}
