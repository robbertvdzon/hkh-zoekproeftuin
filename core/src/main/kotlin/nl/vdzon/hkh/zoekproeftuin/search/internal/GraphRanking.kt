package nl.vdzon.hkh.zoekproeftuin.search.internal

import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence
import nl.vdzon.hkh.zoekproeftuin.search.model.Hit
import nl.vdzon.hkh.zoekproeftuin.search.internal.model.DocumentMatch
import nl.vdzon.hkh.zoekproeftuin.graph.model.SubjectIndex

/** Eén stap via dezelfde knoop. Alleen een rechtstreekse overeenkomst mag die stap starten. */
internal fun rankGraph(rows: List<GraphEvidence>, terms: List<String>): List<Hit> {
    val index = SubjectIndex(rows)
    val events = requestedEvents(index, terms)
    val subject = terms.filterNot { it in setOf("geschiedenis", "vertel", "eens", "iets") }
    val tokens = mutableMapOf<String, List<String>>()
    fun tokenize(text: String) = tokens.getOrPut(text) { words(text) }
    val matches = rows.groupBy { it.documentId }.mapNotNull { (_, group) ->
        directHit(group, terms, events, subject, ::tokenize)
    }
    val direct = rewardRareTerms(matches).top()
    if (direct.isEmpty()) return emptyList()
    val extra = linkedMapOf<Long, Hit>()
    val ranked = direct.map { hit ->
        val id = requireNotNull(hit.nodeId)
        val linked = index.nodes.getValue(id)
        val suggestions = index.candidates(id).map { it.documentId }.distinct().sorted().take(10)
        val others = linked.asSequence().map { it.documentId }.filter { it != hit.documentId }
            .distinct().sorted().take(10).toList()

        if (direct.size < 50) addSuggestions(hit, linked, others, extra)
        hit.copy(relatedDocumentIds = others, candidateDocumentIds = suggestions)
    }
    val directIds = direct.map { it.documentId }.toSet()
    return (ranked + extra.values.filterNot { it.documentId in directIds }).take(50)
}

/** Vul vrije plekken met context. Een bijkomende bron levert geen bewijs voor de eerste treffer. */
private fun addSuggestions(origin: Hit, rows: List<GraphEvidence>, others: List<Long>, extra: MutableMap<Long, Hit>) {
    for (id in others) {
        val example = rows.firstOrNull { it.documentId == id && it.description != null } ?: continue
        val reason = "Via ${example.label} (#${example.nodeId}) uit document ${origin.documentId} · aanvullende bron"
        extra.putIfAbsent(id, Hit(id, 0.5, reason, example.description.orEmpty(), example.nodeId))
    }
}


/** Tel bronnen per zoekwoord. Een veel herhaalde naam binnen één bron telt dus maar één keer. */
private fun rewardRareTerms(matches: List<DocumentMatch>): List<Hit> {
    val frequencies = matches.flatMap { it.terms }.groupingBy { it }.eachCount()
    val common = frequencies.values.maxOrNull() ?: return emptyList()
    val bonus = frequencies.mapValues { (_, count) -> kotlin.math.ln((common + 1.0) / (count + 1.0)) }
    return matches.map { (hit, terms) ->
        val extra = terms.sumOf { bonus.getValue(it) }
        if (extra == 0.0) hit else hit.copy(
            score = hit.score + extra,
            reason = hit.reason + " · zeldzame woorden +" + "%.2f".format(java.util.Locale.ROOT, extra)
        )
    }
}

/** Elk woord telt eenmaal per bron, ook bij meerdere citaten van dezelfde bewering. */
private fun directHit(group: List<GraphEvidence>, terms: List<String>, events: Set<GraphEvidence>,
                      subject: List<String>, tokenize: (String) -> List<String>): DocumentMatch? {
    val weights = mutableMapOf<String, Int>()
    val scored = group.map { row ->
        val shortName = tokenize(row.searchName)
        val names = tokenize(row.label) + shortName
        val facts = tokenize(row.description.orEmpty())
        val score = terms.sumOf { term ->
            val score = when (term) {
                in names -> 2
                in facts -> 1
                else -> 0
            }
            if (score > 0) weights[term] = maxOf(score, weights[term] ?: 0)
            score.toDouble()
        }
        val exact = row.nodeType != null && subject.isNotEmpty() && shortName == subject
        Triple(row, score + (if (row in events) 3 else 0) + (if (exact) 0.25 else 0.0), exact)
    }
    if (weights.isEmpty()) return null
    val winner = scored.maxWith(compareBy({ it.second }, { it.first.description != null }))
    val best = winner.first
    val bonus = if (best in events) 3 else 0
    val explanation = if (bonus > 0) " · gebeurtenis bij naam +$bonus" else ""
    val exact = if (winner.third) " · volledige naam +0,25" else ""
    val hit = Hit(best.documentId, weights.values.sum().toDouble() + bonus + (if (winner.third) 0.25 else 0.0),
        "Knoop ${best.label} · " + weights.entries.joinToString { "${it.key} +${it.value}" } + explanation + exact,
        passage = best.description.orEmpty(), nodeId = best.nodeId)
    return DocumentMatch(hit, weights.keys)
}

private val eventWords = mapOf(
    "G042" to setOf("bouw", "gebouwd", "bouwjaar", "bouwde"),
    "G181" to setOf("restauratie", "gerestaureerd", "restaureerde"),
    "G152" to setOf("geopend", "opening", "opende")
)

// Beperk deze proef tot bouwwerken. Een plaats of straat kan slechts de locatie van de bouw zijn.
private val structures = setOf("E062", "E083", "E157", "E158", "E167", "E233", "E237",
    "E241", "E253", "E304", "E430", "E470", "E499", "E562")

/** Gebruik dezelfde buurt als de viewer, met uitsluitend de genoemde bouwwerken als ingang. */
private fun requestedEvents(index: SubjectIndex, terms: List<String>): Set<GraphEvidence> {
    val requested = eventWords.filterValues { vocabulary -> terms.any { it in vocabulary } }.keys
    if (requested.isEmpty()) return emptySet()
    val subjects = index.nodes.filterValues { group ->
        val node = group.first()
        if (node.nodeType !in structures) return@filterValues false
        val name = words(node.searchName)
        name.isNotEmpty() && terms.containsAll(name)
    }.keys
    return index.neighborhood(subjects).filterTo(mutableSetOf()) {
        it.nodeId in subjects && it.claimType in requested
    }
}
