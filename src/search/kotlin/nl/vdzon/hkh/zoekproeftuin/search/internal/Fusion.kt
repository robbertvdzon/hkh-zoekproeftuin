package nl.vdzon.hkh.zoekproeftuin.search.internal

import nl.vdzon.hkh.zoekproeftuin.search.model.*

/** Proef 28 geeft hoge posities meer invloed. Een ontbrekende route levert geen punten op. */
private const val RANK_OFFSET = 5
private const val VECTOR_WEIGHT = 1.5

private fun points(method: String, rank: Int, hit: Hit): Double {
    // Meerdere verschillende exacte woorden geven de eerste BM25-treffers extra gewicht.
    if (method == "exact" && hit.matchedTerms >= 2) return 3.0 / (2 + rank)
    val weight = if (method == "vector") VECTOR_WEIGHT else 1.0
    return weight / (RANK_OFFSET + rank)
}

/** Elke methode krijgt per bron één stem, ongeacht het aantal fragmenten. */
internal fun fuse(rankings: List<Ranking>): List<Hit> {
    val votes = mutableMapOf<Long, MutableList<Contribution>>()
    for (ranking in rankings.filter { it.issue == null }) {
        ranking.hits.distinctBy { it.documentId }.forEachIndexed { index, hit ->
            val rank = index + 1
            val vote = Contribution(ranking.method, rank, hit.score, points(ranking.method, rank, hit))
            votes.getOrPut(hit.documentId) { mutableListOf() }.add(vote)
        }
    }
    return votes.map { (id, parts) ->
        Hit(id, parts.sumOf { it.points }, "Gewogen RRF · ${parts.size} van ${rankings.size} routes", contributions = parts)
    }.top()
}

internal fun List<Hit>.top() = sortedWith(compareByDescending<Hit> { it.score }.thenBy { it.documentId }).take(50)
