package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.model.Proposal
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

    private val events = setOf("gebouwd","opgericht","geboren","overleden","geopend","getrouwd")
    private fun compact(text: String) = text.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")

    internal fun matches(question: String, terms: List<String>, text: String): Boolean {
        if (terms.any { it !in compact(text) }) return false
        if (Regex("(?i)wanneer|jaar").containsMatchIn(question) && !Regex("\\b[12]\\d{3}\\b").containsMatchIn(text)) return false
        return text.length <= 280 && !Regex("(?i)\\b(mogelijk|vermoedelijk|wellicht|zou)\\b").containsMatchIn(text)
    }
}
