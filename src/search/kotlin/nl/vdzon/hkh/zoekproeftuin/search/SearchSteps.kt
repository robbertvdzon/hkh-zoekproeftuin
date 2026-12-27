package nl.vdzon.hkh.zoekproeftuin.search

import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence
import nl.vdzon.hkh.zoekproeftuin.search.model.Hit
import nl.vdzon.hkh.zoekproeftuin.search.model.Ranking

/** Dezelfde losse bewerkingen als bij de gecombineerde zoekactie. */
interface SearchSteps {
    fun terms(question: String): List<String>
    /** Top 50 unieke documenten. Per directe treffer maximaal tien andere documenten bij de best
     * passende knoop, op document-ID. Alleen vrije plekken worden aangevuld in volgorde van de
     * directe treffers. Bij ‘bouw Kerkzicht’ telt de naam voor 2 punten, een woord in de
     * beschrijving voor 1 en een bouwgebeurtenis bij het genoemde bouwwerk voor 3 extra.
     * Per gevonden term komt ln((hoogste bronfrequentie + 1) / (eigen bronfrequentie + 1))
     * erbij. Bij drie bronnen met ‘bouw’ en één met ‘Kerkzicht’ krijgt die laatste ln(2) extra.
     * Een volledige naam bij een onderwerpsvraag geeft 0,25 extra als doorslag bij gelijkspel.
     * Maximaal tien onbevestigde vergelijkingsbronnen staan apart zonder score. Leeg zonder treffers. */
    fun graphHits(rows: List<GraphEvidence>, terms: List<String>): List<Hit>
    fun current(routes: List<Ranking>): List<Ranking>
    fun combine(routes: List<Ranking>): List<Hit>
}
