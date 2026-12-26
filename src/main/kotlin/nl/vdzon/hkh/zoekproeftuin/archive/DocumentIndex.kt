package nl.vdzon.hkh.zoekproeftuin.archive

import nl.vdzon.hkh.zoekproeftuin.archive.model.*

/** Blader door de geïmporteerde lezingen, ook als een bron geen feiten bevat. */
interface DocumentIndex {
    /** Zoek letterlijk in tekst, metadata, nummer en sleutel. Lege invoer geeft alle bronnen.
     * Bijvoorbeeld “bakker” vindt ook “bakkerij”. Gesorteerd op collectie, nummer en sleutel.
     */
    fun documents(query: Search): List<DocumentEntry>

    /** Alle feiten van één interne bronsleutel in extractievolgorde. Onbekend levert een lege lijst. */
    fun facts(document: String): List<Fact>

    /** Andere bronnen met dezelfde soort en naam bij een graphknoop. De eigen bron valt af.
     * Sorteer op som van 1/aantal bronnen per gedeelde naam. Een zeldzame naam telt zwaarder.
     * Vanaf offset (nulgebaseerd) maximaal limit resultaten. Geen identiteiten samenvoegen.
     */
    fun related(document: String, offset: Int, limit: Int): List<RelatedDocument>
}
