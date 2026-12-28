package nl.vdzon.hkh.zoekproeftuin.extraction

/** Bewijsdragende beweringen van gekozen lezingen per document voor de zoekindex.
 * De zoekdienst filtert de treffers op actuele openbare documenten vóór de rangschikking. */
interface FactTexts {
    /** Letterlijke vindplaatsen per gekozen lezing voor de geselecteerde openbare versies. */
    fun passages(ids: Collection<Long>): Map<Long,String>
    fun searchable(): Map<Long, String>
}
