package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.model.Proposal
import nl.vdzon.hkh.zoekproeftuin.article.model.GraphQuestion
import nl.vdzon.hkh.zoekproeftuin.article.model.FactField
import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphPaths
import nl.vdzon.hkh.zoekproeftuin.extraction.ReadingIndex
import nl.vdzon.hkh.zoekproeftuin.graph.GraphIndex
import nl.vdzon.hkh.zoekproeftuin.search.SearchSteps
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import org.springframework.stereotype.Component

/** Zoek eerst de naam in de graph. Een datum kan ook bij een feit met maar één deelnemer staan. */
@Component
internal class QuickAnswer(private val graph: GraphIndex, private val steps: SearchSteps,
                           private val readings: ReadingIndex, private val sources: TrialSources) {
    fun topic(question: String, literal: Boolean): nl.vdzon.hkh.zoekproeftuin.article.model.Topic {
        val labels = graph.evidence().map { it.label }.distinct()
        val resolved = Topics.resolve(question,labels,literal)
        if (resolved.office != null) return resolved
        val focus = Topics.focus(resolved,steps.terms(resolved.question))
        return resolved.copy(name=focus?.takeIf { resolved.residents || labels.any { label -> Topics.mentions(label,it) } })
    }

    fun find(question: String): Proposal? {
        GraphQuestions.parse(question)?.let { return follow(it) }
        val terms = steps.terms(question).filterNot { it in setOf("wanneer","jaar","welk","door","geschiedenis") }
        val subject = terms.filterNot { it in events }
        if (subject.isEmpty()) return null
        val current = sources.currentIds().toSet()
        val matchesByClaim = graph.evidence().asSequence().filter { it.documentId in current }
            .filter { row -> row.description != null && subject.all { compact(row.label).contains(it) } }
            .filter { row -> matches(question, terms, row.description.orEmpty()) }
            .associateBy { it.claimId }
        if (matchesByClaim.isEmpty()) return null
        val ids = matchesByClaim.values.map { it.documentId }.distinct().take(50)
        return readings.findings(ids).firstOrNull {
            it.claimId in matchesByClaim && it.modality == "gesteld" && matches(question, terms, it.description)
        }?.let { Proposal(it.documentId, it.description) }
    }

    private fun follow(query: GraphQuestion): Proposal? {
        val documents = sources.subjects(query.subject, query.field.personal, query.viaPartner)
        if (documents.size > 1) return null
        val document = documents.singleOrNull()
        if (query.field == FactField.DEATH_PLACE && document == null) return null
        val paths = if (document != null) {
            GraphPaths(graph.evidenceFor(document.id))
        } else {
            val current = sources.currentIds().toSet()
            GraphPaths(graph.evidence().filter { it.documentId in current })
        }
        fun answer(part: GraphQuestion): Proposal? {
            val result = fromPath(part, paths)
            if (document == null) return result
            if (part.field == FactField.DEATH_PLACE) {
                val place = document.fields["death_place"] ?: return null
                if (result == null || !Topics.mentions(result.text, place)) return FieldAnswer.read(part, document)
            }
            return result ?: FieldAnswer.read(part, document)
        }
        val first = answer(query) ?: return null
        if (!query.includeBurial) return first
        val second = answer(query.copy(field = FactField.RESTING_PLACE)) ?: return null
        if (second.documentId != first.documentId) return null
        return Proposal(first.documentId, first.text + " " + second.text, first.fromFields || second.fromFields)
    }

    private fun fromPath(query: GraphQuestion, paths: GraphPaths): Proposal? {
        val path = paths.find(query.subject, query.field.code, query.field.personal, query.viaPartner)
        val id = path.lastOrNull()?.documentId ?: return null
        val verified = readings.findings(listOf(id)).filter { it.modality == "gesteld" && it.proofStatus == "volledig" }
        if (path.any { row -> verified.none { it.claimId == row.claimId && it.description == row.description } }) return null
        val text = path.joinToString(" ") { it.description.orEmpty() }
        val dateRequested = query.field == FactField.BIRTH || query.field == FactField.DEATH
        if (dateRequested && !year.containsMatchIn(path.last().description.orEmpty())) return null
        if (text.length > 420 || uncertain.containsMatchIn(text)) return null
        return Proposal(id, text)
    }

    private val year = Regex("""\b[12]\d{3}\b""")
    private val uncertain = Regex("""(?i)\b(mogelijk|vermoedelijk|wellicht|zou)\b""")
    private val events = setOf("gebouwd","opgericht","geboren","overleden","geopend","getrouwd")
    private fun compact(text: String) = text.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")

    internal fun matches(question: String, terms: List<String>, text: String): Boolean {
        if (terms.any { it !in compact(text) }) return false
        if (Regex("(?i)wanneer|jaar").containsMatchIn(question) && !Regex("\\b[12]\\d{3}\\b").containsMatchIn(text)) return false
        return text.length <= 280 && !Regex("(?i)\\b(mogelijk|vermoedelijk|wellicht|zou)\\b").containsMatchIn(text)
    }
}
