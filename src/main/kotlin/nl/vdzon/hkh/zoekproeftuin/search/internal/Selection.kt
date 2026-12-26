package nl.vdzon.hkh.zoekproeftuin.search.internal

import nl.vdzon.hkh.zoekproeftuin.search.model.Hit
import nl.vdzon.hkh.zoekproeftuin.search.model.Ranking

/** Proef 29. Behoud de rangorde van proef 28. Bij storing blijft de volledige lijst zichtbaar. */
internal fun shortlist(combined: Ranking, routes: List<Ranking>, termCount: Int): List<Long>? {
    if (combined.issue != null || routes.any { it.issue != null }) return null
    val vector = routes.singleOrNull { it.method == "vector" } ?: return null
    val best = vector.hits.firstOrNull()?.score ?: return emptyList()
    return combined.hits.take(10)
        .filter { it.isCloseMatch(best, termCount) }
        .map { it.documentId }
}

private fun Hit.isCloseMatch(best: Double, termCount: Int): Boolean {
    val similarity = contributions.firstOrNull { it.method == "vector" }?.score ?: return false
    if (similarity < best - 0.08) return false
    if (similarity >= 0.50) return true

    // Ook een verkeerd gespelde naam kan voldoende steun krijgen van de woorden in de bron.
    val fuzzy = contributions.firstOrNull { it.method == "fuzzy" }?.score ?: return false
    return similarity >= 0.35 && fuzzy / termCount >= 0.65
}
