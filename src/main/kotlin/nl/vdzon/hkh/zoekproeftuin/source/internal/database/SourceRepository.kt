package nl.vdzon.hkh.zoekproeftuin.source.internal.database

import nl.vdzon.hkh.zoekproeftuin.source.model.*
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.model.ExportRow

internal interface SourceRepository {
    /** Letterlijk in sleutel en tekst, optioneel exacte collectie. Op ID vanaf offset 0,
     * maximaal 1–100 resultaten, zonder score. Lege tekst vindt alle beschreven bronnen. */
    fun search(query: SourceQuery): List<SourceHit>

    /** Lokale bewijsvelden op ID. Onbekende bronnen ontbreken. Alleen voor lokale weergave. */
    fun contexts(ids: Set<String>): Map<String, SourceContext>

    /** Lokale titels, geïndexeerd op bronsleutel. Ontbrekende sleutels worden overgeslagen.
     * Alleen voor het tonen van bewijs, nooit toegevoegd aan de modelinvoer.
     */
    fun titles(ids: Set<String>): Map<String,String>

    /** Geschikte ids per collectie in exportvolgorde, zonder de opgegeven eerdere bronnen.
     * Dezelfde selectie van publieke velden geldt bij het later ophalen van de tekst.
     */
    fun eligibleIds(excluded: Set<String>): Map<String,List<String>>

    /** Met separateFields bevat text uitsluitend vrije tekst (mogelijk leeg) en fields de vaste velden.
     * localFields bevat aanvullende catalogusvelden voor lokale regels. Verstuur deze nooit naar het model.
     * Leest alleen toegestane velden van een beschreven interne bronsleutel.
     * Geeft null bij een ontbrekende bron, ontbrekend internetnummer, lege tekst of contactlink.
     */
    fun findPublicText(id: String, separateFields: Boolean): PublicSource?

    /** Maximaal twaalf beschreven artikelen in exportvolgorde voor de lokale proef. */
    fun articleSample(): List<SourceRecord>

    /** Schrijf nieuwe rijen en weiger een afwijkende versie van dezelfde collectie. */
    fun saveSnapshot(collection: String, rows: List<ExportRow>)
}
