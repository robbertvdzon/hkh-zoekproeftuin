package nl.vdzon.hkh.zoekproeftuin.extraction

import nl.vdzon.hkh.zoekproeftuin.extraction.model.ArticleReading

interface ArticleReadings {
    /** Opgeslagen samenvatting met bewijsvoorstellen, of null. Start nooit een lezing. */
    fun read(version: Long): ArticleReading?

    /** Letterlijke deeltekst zonder hoofdlettergevoeligheid, nieuwste versie eerst.
     * Maximaal 50 versies, inclusief historie. Leeg zoekt alles, geen treffers geeft een lege lijst.
     * Zo vindt "haven" ook "Havenstraat". Geen score. */
    fun search(query: String): List<ArticleReading>
}
