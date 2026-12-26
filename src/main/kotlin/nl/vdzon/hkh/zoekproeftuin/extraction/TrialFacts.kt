package nl.vdzon.hkh.zoekproeftuin.extraction

import nl.vdzon.hkh.zoekproeftuin.extraction.model.GraphFact
import nl.vdzon.hkh.zoekproeftuin.extraction.model.ReadingHit

interface TrialFacts {
    /** Actuele stellige claims met gecontroleerde citaten en getypeerde deelnemers. */
    fun graphInput(): List<GraphFact>

    /** Zoek letterlijk in claims en anekdotes, maximaal 100 per zoekopdracht, nieuwste eerst. */
    fun search(query: String): List<ReadingHit>
}
