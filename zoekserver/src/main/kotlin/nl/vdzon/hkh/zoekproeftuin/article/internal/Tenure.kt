package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.model.Topic

/** Een gedateerde handeling van een ambtsdrager zegt niets over het begin of einde van diens ambt. */
internal object Tenure {
    private val whenAsked = Regex("""(?i)\b(wanneer|hoe lang|hoelang|welke jaren|welke periode|ambtsperiode)\b""")
    private val office = Regex("""(?i)\b(burgemeester|wethouder|voorzitter|directeur|pastoor)\b""")
    private val period = Regex("""(?i)\b([12]\d{3})\s*(?:tot(?: en met)?|t/m|[-–—])\s*([12]\d{3})\b""")
    private val ignore = setOf("was","is","de","van","het","in","te","en","als","voor","heemskerk","een","functie")

    fun detect(question: String): Topic? {
        val role = office.find(question)?.value?.lowercase() ?: return null
        if (!whenAsked.containsMatchIn(question)) return null
        val words = office.replace(whenAsked.replace(question," ")," ").lowercase()
            .split(Regex("""[^\p{L}]+""")).filter { it.length >= 2 && it !in ignore }
        val name = words.lastOrNull() ?: return null
        val asksAboutRole = office.findAll(question).count()>1 ||
            Regex("""(?i)\b(was|hoelang|hoe lang|ambtsperiode)\b""").containsMatchIn(question)
        if (!asksAboutRole) return null
        return Topic(question,name,false,false,false,office=role)
    }

    /** De functie en de achternaam moeten als losse woorden bij elkaar staan. */
    fun mentions(topic: Topic, text: String): Boolean {
        val role = Regex.escape(requireNotNull(topic.office))
        val name = Regex.escape(requireNotNull(topic.name))
        val gap = """(?:[\s,]+[\p{L}.'’-]+){0,4}[\s,]+"""
        return Regex("""(?iu)\b(?:$role$gap$name|$name$gap$role)\b""").containsMatchIn(text)
    }

    fun interval(text: String): String? {
        val years = period.find(text)?.groupValues ?: return null
        if (years[1] > years[2]) return null
        return "${years[1]}–${years[2]}"
    }

    fun supports(topic: Topic, quote: String, answer: String): Boolean {
        val years = interval(answer) ?: return false
        if (!mentions(topic,answer)) return false
        val role = Regex.escape(requireNotNull(topic.office))
        val term = Regex("""(?i)\b$role\b(?:\s+van\s+[\p{L}’-]+)?\s*[,(:]?\s*(?:van\s+)?[12]\d{3}""")
        return quote.split(Regex("""(?<=[!?]|\p{L}{2}\.)\s+""")).any {
            mentions(topic,it) && term.containsMatchIn(it) && interval(it)==years
        }
    }
}
