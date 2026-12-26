package nl.vdzon.hkh.zoekproeftuin.archive

import nl.vdzon.hkh.zoekproeftuin.archive.model.*

/** Lokale proef 18. Geen van deze beweringen is automatisch historisch bevestigd. */
interface FactArchive {
    /** Lees één SQLite-momentopname. Vervang gewijzigde bronnen atomair per groep. */
    fun sync(): SyncResult

    /** Tellingen van de actuele PostgreSQL-import, inclusief bronnen zonder feiten. */
    fun inventory(): Inventory

    /** Zoek letterlijk in namen, waarden, typen, relaties, dateringen, bronnummers en citaten.
     * Bijvoorbeeld “bakker” vindt ook “bakkerij”. Volgorde op bron en volgnummer, zonder score. */
    fun search(query: Search): List<Fact>

    /** Volledige beschikbare invoer van deze extractie, of null bij een onbekende sleutel. */
    fun document(id: String): Document?

    /** Bewijs in modelvolgorde. Posities tellen Unicode-codepunten vanaf nul, einde exclusief. */
    fun evidence(document: String, owner: String): List<Passage>

    /** Zoek startknopen op naam, type, bronnummer of uitgaand predicaat. Exacte naam eerst. */
    fun nodes(query: Search): List<Node>

    /** Alle knopen van één bron. ID’s zijn alleen uniek binnen die bron. */
    fun vertices(document: String): List<Node>

    /** Alle gerichte verbindingen van één bron, in volgorde van de extractie. */
    fun edges(document: String): List<Edge>
}
