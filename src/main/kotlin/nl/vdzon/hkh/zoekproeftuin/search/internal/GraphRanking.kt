package nl.vdzon.hkh.zoekproeftuin.search.internal

import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence
import nl.vdzon.hkh.zoekproeftuin.search.model.Hit

/** Per zoekwoord twee punten voor een knoopnaam of één voor de bijbehorende verbinding. */
internal fun rankGraph(rows: List<GraphEvidence>, terms: List<String>): List<Hit> =
    rows.groupBy { it.documentId }.mapNotNull { (id, group) ->
        val weights = mutableMapOf<String,Int>()
        val best = group.maxBy { row ->
            val names = words(row.label)
            val facts = words(row.description.orEmpty())
            terms.sumOf { term ->
                val score = when (term) {
                    in names -> 2
                    in facts -> 1
                    else -> 0
                }
                if (score > 0) weights[term] = maxOf(score, weights[term] ?: 0)
                score.toDouble()
            }
        }
        if (weights.isEmpty()) null else Hit(id, weights.values.sum().toDouble(),
            "Knoop ${best.label} · " + weights.entries.joinToString { "${it.key} +${it.value}" },
            passage = best.description.orEmpty(), nodeId = best.nodeId)
    }.top()
