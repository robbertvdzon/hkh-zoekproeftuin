package nl.vdzon.hkh.zoekproeftuin.inspection

/** Optionele waarnemer van een uitgevoerde leesquery met de gebonden waarden en gemapte rijen. */
interface QueryObserver {
    fun rows(sql: String, parameters: List<Any>, result: List<*>)
}
