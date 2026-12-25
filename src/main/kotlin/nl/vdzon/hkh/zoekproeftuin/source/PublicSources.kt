package nl.vdzon.hkh.zoekproeftuin.source

/** Eén geselecteerde archiefbron zonder beheervelden. Het id blijft lokaal. */
data class PublicSource(val id: String, val text: String)

interface PublicSources {
    /** Leest alleen toegestane velden van een beschreven interne bronsleutel.
     * Geeft null bij een ontbrekende bron, ontbrekend internetnummer, lege tekst of contactlink.
     */
    fun findPublicText(id: String): PublicSource?
}
