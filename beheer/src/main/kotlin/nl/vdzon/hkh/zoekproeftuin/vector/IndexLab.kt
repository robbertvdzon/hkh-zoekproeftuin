package nl.vdzon.hkh.zoekproeftuin.vector

import nl.vdzon.hkh.zoekproeftuin.vector.model.VectorHit

/** Inspectie van de aparte OpenRouter-index. Alle acties werken zonder betaald verkeer. */
interface IndexLab {
    /** Aantallen actuele documenten en fragmenten in de proefindex. */
    fun coverage(): Map<String, Int>

    /** Herstel uitsluitend volledige, ongewijzigde documenten uit de lokale cache van proef 43. */
    fun restore(): Int

    /** Gebruik de eerder door OpenRouter berekende vraagvector uit proef 43. */
    fun cachedQuestion(question: String): List<VectorHit>

    /** Zoek met het gemiddelde van de best passende tekstfragmenten als vraagvector (cosinus, top 50). */
    fun feedback(terms: List<String>, seeds: Int): List<VectorHit>
}
