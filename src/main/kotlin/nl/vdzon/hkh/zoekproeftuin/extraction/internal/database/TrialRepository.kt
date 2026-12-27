package nl.vdzon.hkh.zoekproeftuin.extraction.internal.database

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.extraction.model.*

internal interface TrialRepository {
    /** Alle gekozen lezingen blijven geldig bij uitbreiding, ook uit eerdere proeven. */
    fun completed(): Set<Long>
    fun record(attempt: Attempt, checked: CheckedReading?)
    /** Alleen een voorlopige claim uit een gekozen lezing mag naar inhoudelijke controle. */
    fun flag(claimId: Long, reason: String): Boolean
    /** Lees de gekozen lezingen in claimvolgorde. Markeer ontbrekende deelnemers om valse paren te voorkomen. */
    fun graph(current: Set<Long>): List<GraphFact>
    fun search(query: String, current: List<Long>, limit: Int = 100): List<ReadingHit>
}
