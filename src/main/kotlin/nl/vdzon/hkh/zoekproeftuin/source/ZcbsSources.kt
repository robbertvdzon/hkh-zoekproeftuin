package nl.vdzon.hkh.zoekproeftuin.source

import nl.vdzon.hkh.zoekproeftuin.source.model.*

/** Lokale versies uit ZCBS. Alle velden, inclusief beheerinformatie, blijven lokaal. */
interface ZcbsSources {
    /** Lees één bronsleutel uit hoofdexport, updates en optionele OCR.
     * De laatste wijziging wint. Identieke inhoud houdt dezelfde versie.
     * Een onbekend nummer levert null op. Bij ongeldige invoer of verlies van
     * eerder opgeslagen OCR wordt de nieuwe versie geweigerd. */
    fun importOne(collection: String, number: String): SourceVersion?

    /** Lees de exacte opgeslagen versie terug, of null bij een onbekende ID. */
    fun read(id: Long): SourceVersion?

    /** Alleen openbare artikelvelden met de volledige OCR op index 35.
     * Null bij ontbrekende OCR, ontbrekende publicatiemarkering of contactgegevens. */
    fun publicArticle(version: SourceVersion): SourceRecord?

    /** Zoek letterlijk in nummer, metadata en OCR van de laatste versies.
     * Optioneel exacte collectie. Op collectie en nummer vanaf offset 0,
     * zonder score. Lege tekst vindt alles, geen treffers geeft een lege lijst. */
    fun search(query: SourceQuery): List<SourceHit>
}
