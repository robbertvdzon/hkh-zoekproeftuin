package nl.vdzon.hkh.zoekproeftuin.graph

import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence

interface GraphIndex {
    /** Alle bevestigde knopen en verbindingen van de laatste opbouw, zonder kandidaatkoppelingen. */
    fun evidence(): List<GraphEvidence>
}
