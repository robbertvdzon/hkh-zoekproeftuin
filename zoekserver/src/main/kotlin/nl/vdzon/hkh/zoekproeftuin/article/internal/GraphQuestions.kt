package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.model.FactField
import nl.vdzon.hkh.zoekproeftuin.article.model.GraphQuestion

/** Enkelvoudige vragen en de combinatie van overlijdensplaats en laatste rustplaats. Bij een onbekende vorm blijft de bestaande route beschikbaar. */
internal object GraphQuestions {
    private val pair = listOf(
        """waar (?:is|werd) (.+?) overleden,? en waar (?:is|werd) (?:hij|zij|deze persoon) begraven""",
        """waar (?:is|werd) (.+?) begraven,? en waar overleed (?:hij|zij|deze persoon)"""
    ).map { Regex(it, RegexOption.IGNORE_CASE) }
    private val patterns = listOf(
        "wanneer (?:is|werd) (.+?) geboren" to FactField.BIRTH,
        "wanneer is (.+?) overleden" to FactField.DEATH,
        "waar (?:is|werd) (.+?) overleden" to FactField.DEATH_PLACE,
        "waar overleed (.+)" to FactField.DEATH_PLACE,
        "waar (?:is|werd) (.+?) begraven" to FactField.RESTING_PLACE,
        "wat is de laatste rustplaats van (.+)" to FactField.RESTING_PLACE,
        "wanneer overleed (.+)" to FactField.DEATH,
        "met wie (?:was|is) (.+?) (?:gehuwd|getrouwd)" to FactField.SPOUSE,
        "wie schreef (.+)" to FactField.AUTHOR,
        "wie fotografeerde (.+)" to FactField.PHOTOGRAPHER,
        "wie maakte (.+)" to FactField.MAKER,
        "wie (?:is|was) de uitgever van (.+)" to FactField.PUBLISHER,
        "wie (?:is|was) de auteur van (.+)" to FactField.AUTHOR
    ).map { (pattern, field) -> Regex(pattern, RegexOption.IGNORE_CASE) to field }
    private val partner = Regex("""(?i)^(?:de )?(?:partner|echtgenoot|echtgenote) van (.+)$""")

    private fun unquote(raw: String): String {
        val text = raw.trim()
        return when {
            text.startsWith("«") -> text.removeSurrounding("«", "»")
            text.startsWith("“") -> text.removeSurrounding("“", "”")
            else -> text.removeSurrounding("\"")
        }.trim()
    }

    fun parse(question: String): GraphQuestion? {
        val text = question.trim().removeSuffix("?").trim()
        for (regex in pair) {
            val name = regex.matchEntire(text)?.groupValues?.get(1) ?: continue
            if (name.length >= 3) return GraphQuestion(name.trim(), FactField.DEATH_PLACE, includeBurial = true)
        }
        for ((regex, field) in patterns) {
            val name = regex.matchEntire(text)?.groupValues?.get(1) ?: continue
            val relative = if (field.personal && field != FactField.SPOUSE) partner.matchEntire(name) else null
            val subject = unquote(relative?.groupValues?.get(1) ?: name)
            if (subject.length < 3 || '?' in subject) return null
            return GraphQuestion(subject, field, relative != null)
        }
        return null
    }
}
