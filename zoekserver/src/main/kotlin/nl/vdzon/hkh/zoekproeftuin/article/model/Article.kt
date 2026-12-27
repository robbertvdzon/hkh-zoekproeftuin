package nl.vdzon.hkh.zoekproeftuin.article.model

/** Een gebeurtenis hoort bij precies één HTTP-antwoord. Bronverwijzingen tellen vanaf één. */
data class Update(val event: String, val data: Any)
data class Proposal(val documentId: Long, val text: String, val fromFields: Boolean = false)
data class Reference(val number: Int, val collection: String, val record: String, val title: String?)
data class Passage(val source: Int, val field: String, val quote: String, val context: Map<String,String> = emptyMap())
data class Fact(val text: String, val proof: Passage)
data class Paragraph(val text: String, val facts: List<Int>, val heading: String = "")
data class Revision(val paragraph: Int, val replacement: String, val reason: String, val facts: List<Int>)

/** Zoek op de herkende naam, behoud de oorspronkelijke invoer voor de terugweg. */
data class Topic(
    val question: String, val name: String?, val residents: Boolean, val present: Boolean,
    val history: Boolean, val alternatives: List<String> = emptyList(), val office: String? = null
)
data class RankedSource(val document: nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument, val score: Int)
data class Edition(val key: String, val paragraphs: List<Paragraph>, val facts: List<Fact>)
data class Photo(val source: Int, val url: String)

data class SearchCost(val usd: java.math.BigDecimal, val complete: Boolean)

/** Zoekaanwijzingen uit de vraag. Ze zijn nooit bewijs voor een historisch antwoord. */
data class QuestionPlan(
    val concrete: Boolean,
    val subject: String? = null,
    val relation: String? = null,
    val period: String? = null
)

data class Analysis(val plan: QuestionPlan, val cost: java.math.BigDecimal?)

/** Letterlijk aangetroffen bouwdatering, zonder conclusie over begin of oplevering. */
data class ConstructionDate(val date: String, val proof: Passage)
