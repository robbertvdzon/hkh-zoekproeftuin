package nl.vdzon.hkh.zoekproeftuin.extraction.internal

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import nl.vdzon.hkh.zoekproeftuin.extraction.model.Claim
import nl.vdzon.hkh.zoekproeftuin.extraction.ClaimExtractor
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceRecord
import org.springframework.stereotype.Component

@Component
internal class MemorialDates : ClaimExtractor {
    private val format = DateTimeFormatter.ofPattern("d-M-uuuu").withResolverStyle(ResolverStyle.STRICT)

    override fun extractDates(record: SourceRecord): List<Claim> {
        if (!record.id.startsWith("bidprent/")) return emptyList()
        val birth = parse(record.fields[8])
        val death = parse(record.fields[22])
        val suspect = birth != null && death != null && (death < birth || death > birth.plusYears(120))
        return listOfNotNull(
            readDate(record, 8, "geboren_op", birth, suspect),
            readDate(record, 22, "overleden_op", death, suspect),
        )
    }

    private fun parse(value: String?): LocalDate? = try {
        value?.trim()?.let { LocalDate.parse(it, format) }?.takeIf { it.year > 0 }
    } catch (_: DateTimeParseException) {
        null
    }

    private fun readDate(record: SourceRecord, index: Int, relation: String, date: LocalDate?, suspect: Boolean): Claim? {
        val raw = record.fields[index]?.takeIf { it.isNotBlank() } ?: return null
        val reason = when {
            date == null -> "onvolledige of ongeldige datum"
            suspect -> "controleer levensduur"
            else -> "rechtstreeks uit datumveld"
        }
        val status = if (date == null || suspect) "REVIEW" else "FIELD"
        return Claim(record.title, relation, date?.toString() ?: raw, date?.year,
            "bronveld", raw, index, 0, status, reason)
    }
}
