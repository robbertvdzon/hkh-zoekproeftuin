package nl.vdzon.hkh.zoekproeftuin.source

import nl.vdzon.hkh.zoekproeftuin.source.model.TextHit

/** Doorzoek de openbare, actuele velden. Documenten op score, daarna ID. */
interface TextIndex {
    /** BM25 op een tijdelijke verzameling, bijvoorbeeld alle gekozen feiten per bron. */
    fun rank(texts: Map<Long, String>, words: List<String>): List<TextHit>

    /** BM25 op actuele openbare velden. Bij ‘noord molen’ telt een zeldzaam woord zwaarder.
     * Herhaling telt steeds minder, een lang document krijgt minder voordeel. Elke term telt
     * eenmaal. Bij gelijke score gaat het laagste document-ID voor. Zonder treffers een lege lijst. */
    fun exact(words: List<String>): List<TextHit>
    /** Som van de beste trigramovereenkomsten per woord vanaf 0,48. Geen match geeft een lege lijst. */
    fun fuzzy(words: List<String>): List<TextHit>
}
