package nl.vdzon.hkh.zoekproeftuin.extraction.internal

import nl.vdzon.hkh.zoekproeftuin.extraction.ClaimExtractor
import nl.vdzon.hkh.zoekproeftuin.extraction.model.Claim
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceRecord
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceVersion
import org.springframework.stereotype.Component

/** Alleen controleerbare veldwaarden en expliciete jaartalparen. Geen model of graphmutaties. */
@Component
internal class LocalFacts(private val dates: ClaimExtractor) {
    private val periods = Regex("""(?<![0-9])\(([12][0-9]{3})\s*[-–]\s*([12][0-9]{3})\)""")

    fun extract(source: SourceVersion): List<Claim> {
        val fields = source.fields
        val id = "${source.collection}/${source.number}"
        val subject = if (source.collection == "bidprent") {
            listOf(fields[7], fields[5]).joinToString(" ").trim()
        } else fields[5].trim()
        if (subject.startsWith("Een nog niet beschreven record")) return emptyList()
        val record = SourceRecord(id, subject.ifBlank { id }, "", fields.withIndex().associate { it.index to it.value })
        return dates.extractDates(record) + fixedFields(source, record) + periodsInText(source)
    }

    private fun fixedFields(source: SourceVersion, record: SourceRecord): List<Claim> {
        val indexes = when (source.collection) {
            "bidprent" -> listOf(6, 23)
            "transcripties" -> listOf(3, 4)
            "artikelen", "library" -> listOf(7, 8)
            "beeldbank", "archief", "objecten" -> listOf(7, 8)
            else -> emptyList()
        }
        val labels = source.labels
        return indexes.mapNotNull { index ->
            val raw = record.fields.getValue(index)
            if (raw.isBlank()) return@mapNotNull null
            Claim(record.title, labels[index].substringAfter(':'), raw.trim(), null, "bronveld",
                raw, index, 0, "FIELD", "Letterlijke cataloguswaarde, geen historische verificatie")
        }
    }

    /** Een periode bij een naam kan ook een ambtstermijn zijn. Leid geen geboorte of overlijden af. */
    private fun periodsInText(source: SourceVersion): List<Claim> {
        val text = source.ocr ?: return emptyList()
        return periods.findAll(text).map { match ->
            Claim("${source.collection}/${source.number}", "vermeldt periode", match.value,
                null, "onzeker", match.value, OCR, match.range.first, "REVIEW",
                "Jaartallen in OCR. Controleer context en betekenis.")
        }.toList()
    }

    companion object {
        const val OCR = 35 // 0 t/m 34 zijn de ongewijzigde ZCBS-velden.
    }
}
