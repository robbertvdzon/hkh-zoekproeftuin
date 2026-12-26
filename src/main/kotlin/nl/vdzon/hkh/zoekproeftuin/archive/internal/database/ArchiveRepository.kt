package nl.vdzon.hkh.zoekproeftuin.archive.internal.database

import nl.vdzon.hkh.zoekproeftuin.archive.model.*

/** Leest de actuele projectie. Geen toegang tot het groeiende SQLite-bestand. */
internal interface ArchiveRepository {
    /** Aantal geïmporteerde rijen per soort. */
    fun inventory(): Inventory
    /** Gefilterde feiten in bronvolgorde, met leesbare namen. */
    fun search(query: Search): List<Fact>
    /** Alle bronvelden of null als de sleutel ontbreekt. */
    fun document(id: String): Document?
    /** Letterlijke passages voor één knoop of feit, in invoervolgorde. */
    fun evidence(document: String, owner: String): List<Passage>
    /** Gepagineerde startknopen, exacte namen eerst. */
    fun nodes(query: Search): List<Node>
    /** Alle knopen uit één document, op lokale sleutel. */
    fun vertices(document: String): List<Node>
    /** Alle relaties uit één document, op feitnummer. */
    fun edges(document: String): List<Edge>
}
