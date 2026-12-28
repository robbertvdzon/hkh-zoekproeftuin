package nl.vdzon.hkh.zoekproeftuin.graph

import nl.vdzon.hkh.zoekproeftuin.graph.model.Neighborhood

/** Verken de afgeleide verbindingen uit één bron, zonder gelijknamige personen samen te voegen. */
interface KnowledgeGraph {
    /**
     * Vind alle bereikbare knopen binnen één tot drie stappen, of null bij een onbekende start.
     * De richting bepaalt welke paden worden gevolgd. De oorspronkelijke pijlen blijven intact.
     */
    fun explore(document: String, focus: String, depth: Int, direction: String): Neighborhood?
}
