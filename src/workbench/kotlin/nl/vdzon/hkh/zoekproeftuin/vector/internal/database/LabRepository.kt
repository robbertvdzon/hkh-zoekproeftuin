package nl.vdzon.hkh.zoekproeftuin.vector.internal.database

internal interface LabRepository {
    /** Aantal fragmenten per document voor één model. */
    fun counts(model: String): Map<Long, Int>
    /** Gemiddelde vector van maximaal seeds passages met de meeste overeenkomende woorden. */
    fun centroid(model: String, ids: List<Long>, words: List<String>, seeds: Int): List<Double>?
    /** Verwijder uitsluitend de modelvectoren van documenten die direct opnieuw worden ingevoerd. */
    fun clear(model: String, ids: List<Long>)
}
