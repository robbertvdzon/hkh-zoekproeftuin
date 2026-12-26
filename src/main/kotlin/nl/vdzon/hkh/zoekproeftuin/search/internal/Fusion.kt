package nl.vdzon.hkh.zoekproeftuin.search.internal

import nl.vdzon.hkh.zoekproeftuin.search.model.*

/** Rang 1 geeft 1/61 punt. Elke methode krijgt per bron één stem, ongeacht het aantal fragmenten. */
internal fun fuse(rankings: List<Ranking>): List<Hit> {
    val votes = mutableMapOf<Long, MutableList<Contribution>>()
    for (ranking in rankings.filter { it.issue == null }) {
        ranking.hits.distinctBy { it.documentId }.forEachIndexed { index, hit ->
            val rank = index + 1
            val vote = Contribution(ranking.method, rank, hit.score, 1.0 / (60 + rank))
            votes.getOrPut(hit.documentId) { mutableListOf() }.add(vote)
        }
    }
    return votes.map { (id, parts) ->
        Hit(id, parts.sumOf { it.points }, "RRF · ${parts.size} van 4 routes", contributions = parts)
    }.top()
}

internal fun List<Hit>.top() = sortedWith(compareByDescending<Hit> { it.score }.thenBy { it.documentId }).take(50)
