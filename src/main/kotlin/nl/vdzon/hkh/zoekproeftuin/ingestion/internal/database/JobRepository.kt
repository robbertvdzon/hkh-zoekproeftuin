package nl.vdzon.hkh.zoekproeftuin.ingestion.internal.database

import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model.CollectionStatus
import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model.JobOutcome

internal interface JobRepository {
    /** Neem het exclusieve importslot op deze database. Altijd vrijgeven met use. */
    fun lock(): AutoCloseable

    /** Herstel onder het importslot de rij uit publieke versies en gekozen lezingen. */
    fun reconcile(current: Map<String, List<Long>>, completed: Set<Long>)

    /** Openstaande versies als verzameling. De coördinator bepaalt de volgorde. */
    fun pending(): Set<Long>

    /** Tel actuele en afgeronde documenten per collectie. */
    fun counts(): Map<String, CollectionStatus>

    /** Zoek de status van één versie, ook als deze is vervangen. */
    fun status(id: Long): String?

    /** Reserveer één document atomair. Alleen een handmatige start mag REVIEW heropenen. */
    fun begin(id: Long, manual: Boolean): Boolean

    /** Sluit de lopende poging af. Bewaar alleen een technische melding. */
    fun finish(id: Long, outcome: JobOutcome, issue: String? = null)
}
