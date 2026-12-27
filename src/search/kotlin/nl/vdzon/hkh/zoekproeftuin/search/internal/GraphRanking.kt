package nl.vdzon.hkh.zoekproeftuin.search.internal

import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence
import nl.vdzon.hkh.zoekproeftuin.search.model.Hit

/** Eén stap via dezelfde knoop. Alleen een rechtstreekse overeenkomst mag die stap starten. */
internal fun rankGraph(rows: List<GraphEvidence>, terms: List<String>): List<Hit> {
    val direct = rows.groupBy { it.documentId }.mapNotNull { (_, group) -> directHit(group, terms) }.top()
    if (direct.isEmpty()) return emptyList()
    val nodes = rows.groupBy { it.nodeId }
    val extra = linkedMapOf<Long, Hit>()
    val ranked = direct.map { hit ->
        val linked = nodes.getValue(requireNotNull(hit.nodeId))
        val others = linked.asSequence().map { it.documentId }.filter { it != hit.documentId }
            .distinct().sorted().take(10).toList()
        if (others.isEmpty()) return@map hit
        if (direct.size < 50) addSuggestions(hit, linked, others, extra)
        hit.copy(relatedDocumentIds = others)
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

/** Elk woord telt eenmaal per bron, ook bij meerdere citaten van dezelfde bewering. */
private fun directHit(group: List<GraphEvidence>, terms: List<String>): Hit? {
    val weights = mutableMapOf<String, Int>()
    val scored = group.map { row ->
        val names = words(row.label) + words(row.searchName)
        val facts = words(row.description.orEmpty())
        row to terms.sumOf { term ->
            val score = when (term) {
                in names -> 2
                in facts -> 1
                else -> 0
            }
            if (score > 0) weights[term] = maxOf(score, weights[term] ?: 0)
            score.toDouble()
        }
    }
    if (weights.isEmpty()) return null
    val best = scored.maxWith(compareBy({ it.second }, { it.first.description != null })).first
    return Hit(best.documentId, weights.values.sum().toDouble(),
        "Knoop ${best.label} · " + weights.entries.joinToString { "${it.key} +${it.value}" },
        passage = best.description.orEmpty(), nodeId = best.nodeId)
}
