package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.model.*
import nl.vdzon.hkh.zoekproeftuin.openrouter.RouterStream
import tools.jackson.databind.ObjectMapper

/** Lees alleen woorden uit de vraag terug. Bij twijfel krijgt het artikel voorrang. */
internal class QuestionAnalysis(private val router: RouterStream, private val json: ObjectMapper) {
    private val prompt = requireNotNull(javaClass.getResource("/article/question.txt")).readText()

    fun analyse(topic: Topic): Analysis {
        val lines = mutableListOf<String>()
        val cost = router.lines(prompt, topic.question, 150) { lines.add(it) }
        val plan = runCatching { parse(topic, lines.single()) }.getOrNull()
        return Analysis(plan ?: fallback(topic), cost)
    }

    private fun parse(topic: Topic, line: String): QuestionPlan {
        val row = json.readTree(line)
        fun extract(field: String) = row.path(field).asString("").trim().takeIf {
            it.length in 2..90 && topic.question.contains(it, ignoreCase = true)
        }
        val kind = row.path("soort").asString("")
        require(kind in setOf("open", "concreet"))
        val concrete = when {
            topic.residents || overview.containsMatchIn(topic.question) -> false
            fallback(topic).concrete -> true
            else -> kind == "concreet"
        }
        val period = extract("tijd")?.takeUnless { it.lowercase() in setOf("wanneer", "jaar", "welk jaar", "welke datum") }
        return QuestionPlan(concrete, extract("naam"), extract("relatie"), period)
    }

    companion object {
        private val overview = Regex("""(?i)\b(vertel|geschiedenis van|overzicht|biografie|wat weet je|schrijf)\b""")
        private val specific = Regex("""(?i)^\s*(wanneer|vanaf wanneer|sinds wanneer|tot wanneer|in welk jaar|op welke datum|hoeveel|waar ligt|wie bouwde|wie (was|is) (de |het )?(architect|ontwerper|auteur|oprichter|voorzitter|eigenaar|maker) van)\b""")

        private val simpleDate = Regex("""(?i)^(wanneer|in welk jaar|op welke datum)\b[^?!.]{1,90}\b(gebouwd|opgericht|geopend|geboren|overleden|getrouwd)\s*\??$""")
        private val combined = Regex("""(?i)\b(en|of|waarom|hoe|ook)\b""")

        /** Eén expliciete feitvraag mag haar graphantwoord al tonen tijdens de modelanalyse. */
        fun directDate(topic: Topic) = !topic.residents && topic.office == null &&
            (simpleDate.matches(topic.question) || GraphQuestions.parse(topic.question) != null) &&
            !combined.containsMatchIn(topic.question) &&
            !overview.containsMatchIn(topic.question)

        fun fallback(topic: Topic): QuestionPlan {
            val graphQuestion = GraphQuestions.parse(topic.question)
            val single = !combined.containsMatchIn(topic.question) &&
                (specific.containsMatchIn(topic.question) || graphQuestion != null)
            val concrete = !topic.residents && !overview.containsMatchIn(topic.question) &&
                (topic.office != null || single || graphQuestion?.includeBurial == true)
            return QuestionPlan(concrete)
        }
    }
}
