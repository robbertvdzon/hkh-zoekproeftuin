package nl.vdzon.hkh.zoekproeftuin.extraction

import nl.vdzon.hkh.zoekproeftuin.extraction.model.ReadingHit

interface ReadingIndex {
    /** Alle beweringen en anekdotes uit de gekozen lezingen van deze documentversies, op claim-ID. */
    fun findings(ids: List<Long>): List<ReadingHit>
}
