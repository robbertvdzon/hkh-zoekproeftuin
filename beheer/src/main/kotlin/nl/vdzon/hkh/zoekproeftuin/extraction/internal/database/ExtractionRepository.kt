package nl.vdzon.hkh.zoekproeftuin.extraction.internal.database

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.extraction.model.*

internal interface ExtractionRepository {
    /** Alle gekozen lezingen blijven geldig bij uitbreiding, ook uit eerdere proeven. */
    fun completed(): Set<Long>
    /** De onbewerkte tussenstand van de laatste gepauzeerde of ongeldige lezing
     * van dit ene document, alleen bij dezelfde model- en promptversie. Anders null. */
    fun partial(documentId: Long, model: String, prompt: String): String?

    /** Schrijf één poging binnen de transactie van de lezer. Een succesvolle poging
     * bevat de gecontroleerde lezing van exact dezelfde documentversie. Het unieke
     * databasecontract weigert een tweede gekozen lezing, ook bij gelijktijdige starts. */
    fun record(attempt: Attempt, checked: CheckedReading?): Long
    /** Alleen een voorlopige claim uit een gekozen lezing mag naar inhoudelijke controle. */
    fun flag(claimId: Long, reason: String): Boolean
    /** Lees de gekozen lezingen in claimvolgorde. Markeer ontbrekende deelnemers om valse paren te voorkomen. */
    fun graph(current: Set<Long>): List<GraphFact>
    fun search(query: String, current: List<Long>, limit: Int = 100): List<ReadingHit>
}
