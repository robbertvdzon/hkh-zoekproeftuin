package nl.vdzon.hkh.zoekproeftuin.graph

import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence

interface GraphIndex {
    /** Alle bevestigde knopen, verbindingen en beweringen zonder lijn van de laatste opbouw, zonder kandidaatkoppelingen. */
    fun evidence(): List<GraphEvidence>

    /** Zelfde knopen en feiten voor één vrijgegeven document, op bewering en knoop.
     * De aanroeper controleert de actualiteit. Bij een onbekend ID is de lijst leeg. */
    fun evidenceFor(documentId: Long): List<GraphEvidence>
}
