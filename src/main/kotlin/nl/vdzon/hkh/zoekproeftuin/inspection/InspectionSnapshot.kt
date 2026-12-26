package nl.vdzon.hkh.zoekproeftuin.inspection

import nl.vdzon.hkh.zoekproeftuin.inspection.model.*

/** Doorzoek de afzonderlijke lokale proefkopie. Zonder kopie geven beide operaties null. */
interface InspectionSnapshot {
    /** Geeft het tijdstip, alle tabellen, de kolomvolgorde en de doelen van de vreemde sleutels. */
    fun catalog(): Snapshot?

    /**
     * Filter exact op één of meer sleutels en lees op volgorde van id, vanaf pagina 1.
     * Kies 10, 25, 50 of 100 rijen. Een lege pagina behoudt het totale aantal treffers.
     * Onbekende tabellen, andere kolommen en ongeldige paginering geven IllegalArgumentException.
     */
    fun search(query: PageQuery): TablePage?
}
