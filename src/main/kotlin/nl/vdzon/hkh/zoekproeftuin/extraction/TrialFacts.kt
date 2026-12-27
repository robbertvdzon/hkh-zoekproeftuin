package nl.vdzon.hkh.zoekproeftuin.extraction

import nl.vdzon.hkh.zoekproeftuin.extraction.model.GraphFact
import nl.vdzon.hkh.zoekproeftuin.extraction.model.ReadingHit

interface TrialFacts {
    /** Actuele voorlopige claims met minstens één gecontroleerde, getypeerde deelnemer. Een onvolledige groep levert alleen vindplaatsen op. */
    fun graphInput(): List<GraphFact>

    /** Zoek in claims, deelnemers en anekdotes (VV20 vindt ook VV ’20), maximaal 100 per zoekopdracht, nieuwste eerst. */
    fun search(query: String): List<ReadingHit>
}
