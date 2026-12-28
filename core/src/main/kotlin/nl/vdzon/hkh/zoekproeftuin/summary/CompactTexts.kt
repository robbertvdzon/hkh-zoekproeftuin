package nl.vdzon.hkh.zoekproeftuin.summary

/** Alleen de gekozen samenvatting bij de gekozen lezing van de opgegeven openbare versies.
 * Ontbrekende teksten vallen weg. Het resultaat is voor selectie, nooit voor bewijs. */
interface CompactTexts {
    fun read(ids: Collection<Long>): Map<Long, String>
    /** Zoek op samenvatting én compacte tekst. Geef de score per document vanaf 0,48 per term. */
    fun fuzzy(terms: List<String>): Map<Long, Double>
    fun searchable(): Map<Long, String>
}
