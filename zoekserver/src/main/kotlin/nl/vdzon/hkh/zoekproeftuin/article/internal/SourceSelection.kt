package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.model.*
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import nl.vdzon.hkh.zoekproeftuin.search.model.SearchResult
import org.springframework.stereotype.Component

/** Vul de gecombineerde treffers aan met de letterlijk genoemde naam. Lees uitsluitend actuele versies. */
@Component
internal class SourceSelection(
    private val sources: TrialSources,
    private val facts: nl.vdzon.hkh.zoekproeftuin.extraction.FactTexts? = null,
    private val compact: nl.vdzon.hkh.zoekproeftuin.summary.CompactTexts? = null,
    @org.springframework.beans.factory.annotation.Value("\${hkh.search.variant:E}") private val variant: String = "E"
) {
    val dynamic get() = variant == "E"

    /** Kies de kortste volledige leesvorm. De citaten zitten al in de feitenbank. */
    fun excerpts(docs: List<TrialDocument>): Map<Long,String> {
        if (variant !in setOf("C","D","E") || compact == null || facts == null) return emptyMap()
        val texts = compact.read(docs.map { it.id })
        val quotes = facts.passages(texts.keys)
        return docs.mapNotNull { doc ->
            val synopsis = texts[doc.id] ?: return@mapNotNull null
            val evidence = quotes[doc.id]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val reading = "$synopsis\nLetterlijke passages\n$evidence"
            if (reading.length < doc.fields.values.sumOf { it.length }) doc.id to reading else null
        }.toMap()
    }

    private val dwelling = Regex("""(?i)\b(woonhuis|woonde[n]?|bewoon\w+|bewoner\w*|gezin|woning van|familie)\b""")

    /** Deze volledige tekstscan kan al lopen terwijl de gecombineerde ranglijst wordt gemaakt. */
    fun named(topic: Topic) = topic.name?.let { name ->
        if (!dynamic) sources.search(name,0) else
            generateSequence(0) { it + 100 }.map { sources.search(name,it) }
                .takeWhile { it.isNotEmpty() }.flatten().toList()
    }.orEmpty()

    fun select(topic: Topic, result: SearchResult, first: Long?, named: List<TrialDocument>,
               plan: QuestionPlan = QuestionPlan(false)): List<TrialDocument> {
        val hits = result.rankings.first { it.method=="combined" }.hits
        val minimum = (hits.firstOrNull()?.score ?: 0.0) * 0.05
        val relevant = if (dynamic) hits.takeWhile { it.score >= minimum } else hits.take(32)
        val ids = relevant.map { it.documentId }
        val current = sources.currentIds().toSet()
        val requested = (listOfNotNull(first)+ids).distinct().filter { it in current }
        val byId = sources.currentById(requested)
        val primary = requested.mapNotNull(byId::get)
        val ranked = (primary+named).distinctBy { it.id }.filter { it.id in current }.mapNotNull { doc ->
            val weight = if (doc.id == first) 200 else (32-ids.indexOf(doc.id).let { if (it < 0) 32 else it }).coerceAtLeast(0)
            rank(doc,topic,weight + relevance(doc, plan),result.documents[doc.id]?.claims?.size ?: 0)
        }.sortedByDescending { it.score }
        val candidates = ranked.map { it.document }.filter { matchesIdentity(topic.question,plan.subject,it) }
        return spread(focusOnSubject(candidates, topic, plan))
    }

    /** Gebruik bij een nieuw herkende eigennaam alleen directe treffers wanneer die bestaan.
     * Als er geen zijn, blijven de kandidaten met een afwijkende schrijfwijze beschikbaar. */
    private fun focusOnSubject(docs: List<TrialDocument>, topic: Topic, plan: QuestionPlan): List<TrialDocument> {
        val subject = plan.subject ?: return docs
        if (topic.name != null || subject.length < 3) return docs
        return docs.filter { doc ->
            doc.fields.values.any { Topics.mentions(it, subject) }
        }.ifEmpty { docs }
    }

    /** Beloon de gevraagde naam, handeling en periode zonder alternatieve spellingen uit te sluiten. */
    private fun relevance(doc: TrialDocument, plan: QuestionPlan): Int {
        val text = doc.fields.values.joinToString(" ")
        fun bonus(term: String?, points: Int) = if (term != null && Topics.mentions(text, term)) points else 0
        return bonus(plan.subject, 30) + bonus(plan.relation, 10) + bonus(plan.period, 8)
    }

    internal fun rank(doc: TrialDocument, topic: Topic, weight: Int, claims: Int): RankedSource? {
        val text = doc.fields.values.joinToString(" ")
        val name = topic.name
        if (name != null && !Topics.mentions(text,name)) return null
        if (topic.office != null && !Tenure.mentions(topic,text)) return null
        val street = doc.fields["street"].orEmpty()
        var score = weight + claims.coerceAtMost(6)*2
        if (name != null && Topics.mentions(street,name)) score += 16
        if (name != null && Topics.mentions(doc.title.orEmpty(),name)) score += 12
        if (topic.office != null && Tenure.interval(text) != null) score += 40
        if (topic.residents && dwelling.containsMatchIn(text)) score += 40
        if (topic.history && !doc.fields["ocr"].isNullOrBlank()) score += 22
        if (topic.history && !doc.fields["photo_date"].isNullOrBlank()) score += 6
        return RankedSource(doc,score)
    }

    /** Laat naast overzichtsartikelen ruimte voor korte bijschriften en kleine collecties. */
    private fun spread(docs: List<TrialDocument>): List<TrialDocument> {
        val selected = mutableListOf<TrialDocument>()
        val seen = mutableSetOf<String>()
        val photos = docs.filter { it.collection=="beeldbank" }.take(6)
        val order = docs.take(1)+photos+docs.distinctBy { it.collection }+docs
        val compressed = excerpts(docs)
        var remaining = 120000
        for (doc in order.distinctBy { it.id }) {
            val text = doc.fields.values.joinToString(" ")
            val key = text.lowercase().filter { it.isLetterOrDigit() }
            val length = compressed[doc.id]?.length ?: text.length
            if (length > remaining || !seen.add(key)) continue
            remaining -= length
            selected.add(doc)
            if (!dynamic && selected.size == 28) break
        }
        return selected
    }
}

/** Geen biografie op basis van één voornaam. Houd ook rekening met omgekeerde naamvelden. */
internal fun matchesIdentity(question: String, subject: String?, doc: TrialDocument): Boolean {
    if (!question.trimStart().startsWith("wie ",ignoreCase=true)) return true
    val name = subject?.trim()?.split(Regex("""\s+""")) ?: return true
    if (name.size < 2) return true
    val fields = doc.fields.values
    return fields.any { Topics.mentions(it,name.last()) } &&
        (name.first().firstOrNull()?.isUpperCase() != true || fields.any { Topics.mentions(it,name.first()) })
}
