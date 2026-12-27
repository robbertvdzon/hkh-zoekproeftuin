package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.model.Topic

/** Een andere gebeurtenis is geen tegenbewijs. Een losse einddatum bevestigt geen heel tijdvak. */
internal object EvidenceRules {
    private val interval = Regex("""\b([12]\d{3})\s*[-–/]\s*(\d{2})\b""")
    private val year = Regex("""\b[12]\d{3}\b""")
    private val construction = Regex("""(?i)\b(gebouwd|bouw|bouwjaar|verrees|opgetrokken)\b""")
    private val dwelling = Regex("""(?i)\b(woonde[n]?|woont|wonen|bewoner[s]?|bewoonde[n]?|bewoond|woonachtig|woonhuis van|woning van|gewoond)\b""")
    private val figurative = Regex("""(?i)['‘’“”"]bewoners?['‘’“”"]""")

    fun resident(topic: Topic, person: String, quote: String, street: String): Boolean {
        val name = topic.name ?: return false
        if (person.length < 3 || !quote.contains(person,true) || figurative.containsMatchIn(quote)) return false
        val number = Regex("""(?i)${Regex.escape(name)}\s+(\d{1,4}[a-z]?)\b""")
            .find(topic.question)?.groupValues?.get(1)
        val address = if (number == null) name else "$name $number"
        return dwelling.containsMatchIn(quote) && (Topics.mentions(quote,address) || Topics.mentions(street,address))
    }

    private fun years(text: String): Set<String> {
        val expanded = interval.replace(text) { match ->
            val start = match.groupValues[1].toInt()
            val end = start / 100 * 100 + match.groupValues[2].toInt()
            "$start tot ${if (end < start) end+100 else end}"
        }
        return year.findAll(expanded).map { it.value }.toSet()
    }

    fun sameYears(summary: String, readings: List<String>) =
        years(summary) == readings.flatMap { years(it) }.toSet()

    fun relevant(topic: Topic, baseline: String?, answer: String, quote: String): Boolean {
        if (topic.history) return baseline != null && same(baseline,answer) && years(quote).containsAll(years(baseline))
        if (!construction.containsMatchIn(topic.question)) return true
        val genericChurch = topic.name?.endsWith("kerk",true)==true &&
            Regex("""(?i)\bde kerk (werd|is)\b""").containsMatchIn(quote)
        return construction.containsMatchIn(answer) && construction.containsMatchIn(quote) &&
            (genericChurch || topic.name == null || Topics.mentions(answer,topic.name) || Topics.mentions(quote,topic.name))
    }

    private fun same(a: String, b: String) = a.lowercase().filter { it.isLetterOrDigit() } ==
        b.lowercase().filter { it.isLetterOrDigit() }

    fun compare(baseline: String, answer: String, quote: String, verdict: String): String {
        val expected = years(baseline)
        val actual = years(answer)
        val cited = years(quote)
        if (!cited.containsAll(actual)) return "gedeeltelijk"
        if (expected.isEmpty() || actual.isEmpty()) return if (same(baseline,answer)) verdict else "gedeeltelijk"
        if ((actual - expected).isNotEmpty()) return "afwijkend"
        if (actual != expected) return "gedeeltelijk"
        val sameBuild = listOf(baseline,answer,quote).all(construction::containsMatchIn)
        return if (sameBuild || same(baseline,answer)) verdict else "gedeeltelijk"
    }
}
