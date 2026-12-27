package nl.vdzon.hkh.zoekproeftuin.search

import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence
import nl.vdzon.hkh.zoekproeftuin.search.model.Hit
import nl.vdzon.hkh.zoekproeftuin.search.model.Ranking

/** Dezelfde losse bewerkingen als bij de gecombineerde zoekactie. */
interface SearchSteps {
    fun terms(question: String): List<String>
    fun graphHits(rows: List<GraphEvidence>, terms: List<String>): List<Hit>
    fun current(routes: List<Ranking>): List<Ranking>
    fun combine(routes: List<Ranking>): List<Hit>
}
