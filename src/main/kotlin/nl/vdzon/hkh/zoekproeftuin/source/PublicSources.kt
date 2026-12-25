package nl.vdzon.hkh.zoekproeftuin.source

/** Eén geselecteerde archiefbron zonder beheervelden. Het id blijft lokaal. */
data class PublicSource(val id: String, val text: String, val fields: Map<String, String> = emptyMap())

interface PublicSources {
    /** Lokale titels, geïndexeerd op bronsleutel. Ontbrekende sleutels worden overgeslagen.
     * Alleen voor het tonen van bewijs, nooit toegevoegd aan de modelinvoer.
     */
    fun titles(ids: Set<String>): Map<String,String>

    /** Geschikte ids per collectie in exportvolgorde, zonder de opgegeven eerdere bronnen.
     * Dezelfde selectie van publieke velden geldt bij het later ophalen van de tekst.
     */
    fun eligibleIds(excluded: Set<String>): Map<String,List<String>>

    /** Met separateFields bevat text uitsluitend vrije tekst (mogelijk leeg) en fields de vaste velden.
     * Leest alleen toegestane velden van een beschreven interne bronsleutel.
     * Geeft null bij een ontbrekende bron, ontbrekend internetnummer, lege tekst of contactlink.
     */
    fun findPublicText(id: String, separateFields: Boolean): PublicSource?
}
