package nl.vdzon.hkh.zoekproeftuin.source

import nl.vdzon.hkh.zoekproeftuin.source.model.TextHit

/** Doorzoek de openbare, actuele velden. Maximaal 50 documenten op score, daarna ID. */
interface TextIndex {
    /** Aantal exacte woorden plus een kleine bonus voor herhaling. */
    fun exact(words: List<String>): List<TextHit>
    /** Som van de beste trigramovereenkomsten per woord vanaf 0,48. Geen match geeft een lege lijst. */
    fun fuzzy(words: List<String>): List<TextHit>
}
