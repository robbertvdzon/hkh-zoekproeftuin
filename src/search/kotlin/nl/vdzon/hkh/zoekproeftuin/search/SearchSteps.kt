package nl.vdzon.hkh.zoekproeftuin.search

import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence
import nl.vdzon.hkh.zoekproeftuin.search.model.Hit
import nl.vdzon.hkh.zoekproeftuin.search.model.Ranking

/** Dezelfde losse bewerkingen als bij de gecombineerde zoekactie. */
interface SearchSteps {
    fun terms(question: String): List<String>
    /** Top 50 unieke documenten. Per directe treffer maximaal tien andere documenten bij de best
     * passende knoop, op document-ID. Alleen vrije plekken worden aangevuld in volgorde van de
     * directe treffers. Geen verdere uitbreiding. Leeg zonder treffers. */
    fun graphHits(rows: List<GraphEvidence>, terms: List<String>): List<Hit>
    fun current(routes: List<Ranking>): List<Ranking>
    fun combine(routes: List<Ranking>): List<Hit>
}
