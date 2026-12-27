package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.model.ConstructionDate
import nl.vdzon.hkh.zoekproeftuin.article.model.Passage
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument

/** Extra vindplaatsen voor een bouwjaarvraag. Ze tellen nooit zelfstandig als bevestiging. */
internal object ConstructionDates {
    private val question = Regex("""(?i)^(?:wanneer|in welk jaar|op welke datum) (?:werd|is) (?:de |het )?(.{3,90}?) gebouwd\s*\??$""")
    private const val YEAR = """[12]\d{3}"""
    private const val DATE = """($YEAR)(?:\s*(?:[-–/]|tot|en)\s*($YEAR|\d{2}))?\b"""
    private val before = Regex("""(?i)\b(?:in|tussen)\s+$DATE\s+gebouwd\b""")
    private val after = Regex("""(?i)\bgebouwd\s+(?:in|tussen)\s+$DATE""")
    private val noun = Regex("""(?i)(kerk|molen|school|huis|kasteel|toren|kapel|brug|zaal)$""")

    fun find(text: String, documents: List<TrialDocument>): List<ConstructionDate> {
        val subject = question.matchEntire(text.trim())?.groupValues?.get(1) ?: return emptyList()
        val kind = noun.find(subject)?.value
        if (kind.equals(subject, true)) return emptyList()
        val name = Regex.escape(subject.removeSuffix(kind.orEmpty()).trimEnd()) +
            if (kind == null) "" else """\s*""" + Regex.escape(kind)
        val named = Regex("""(?i)(?<![\p{L}\d])$name\b""")
        return documents.flatMapIndexed { index, doc ->
            doc.fields.flatMap { (field, body) ->
                (before.findAll(body) + after.findAll(body)).mapNotNull { match ->
                    val quote = context(body, match, named, kind) ?: return@mapNotNull null
                    val date = format(match) ?: return@mapNotNull null
                    ConstructionDate(date, Passage(index + 1, field, quote))
                }.toList()
            }
        }.distinctBy { it.proof.source to it.date }
    }

    private fun context(body: String, match: MatchResult, named: Regex, kind: String?): String? {
        val start = match.range.first
        val prefix = body.substring(maxOf(0, start - 750), start)
        val anchor = named.findAll(prefix).lastOrNull() ?: return null
        val between = prefix.substring(anchor.range.last + 1)
        val direct = between.trim().matches(Regex("""(?i)(?:werd|is|(?:gezien|gefotografeerd) (?:vanaf|vanuit) [^.,;\n]{1,70},|,)?""")) ||
            (kind != null && between.trim().matches(Regex("""(?i)(?:de|het) $kind (?:van|aan) [^\n,;]{1,60} (?:werd|is)""")))
        if (!direct) {
            if (kind == null) return null
            // Een terugverwijzing mag alleen binnen dezelfde passage en zonder ander benoemd gebouw.
            val reference = Regex("""(?i)\b(?:de|het) $kind (?:werd|is)\s*$""")
            if (!reference.containsMatchIn(between)) return null
            if (Regex("""(?i)\b(?:de|het|een|sint|st\.?)\s+\p{L}+[- ]?$kind\b|\n\s*\n""").containsMatchIn(between)) return null
            if (!Regex("""(?i)\b(?:werd|is)\s+(?:in|tussen)\s+$YEAR[^\n]{0,20}gebouwd""").containsMatchIn(between)) return null
        }
        val from = start - prefix.length + anchor.range.first
        val end = match.range.last + 1
        return body.substring(from, end)
    }

    private fun format(match: MatchResult): String? {
        val start = match.groupValues[1].toInt()
        val last = match.groupValues[2]
        if (last.isEmpty()) return start.toString()
        val end = if (last.length == 2) start / 100 * 100 + last.toInt() else last.toInt()
        if (end < start) return null
        return "$start–$end"
    }
}
