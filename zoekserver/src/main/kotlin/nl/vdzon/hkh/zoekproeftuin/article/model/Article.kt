package nl.vdzon.hkh.zoekproeftuin.article.model

/** Een gebeurtenis hoort bij precies één HTTP-antwoord. Bronverwijzingen tellen vanaf één. */
data class Update(val event: String, val data: Any)
data class Proposal(val documentId: Long, val text: String)
data class Reference(val number: Int, val collection: String, val record: String, val title: String?)
data class Passage(val source: Int, val field: String, val quote: String)
data class Fact(val text: String, val proof: Passage)
data class Paragraph(val text: String, val facts: List<Int>)
data class Revision(val paragraph: Int, val replacement: String, val reason: String, val facts: List<Int>)
