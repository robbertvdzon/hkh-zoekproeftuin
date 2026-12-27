package nl.vdzon.hkh.zoekproeftuin.inspection.internal.database

import nl.vdzon.hkh.zoekproeftuin.inspection.model.*

/** Alleen de eigen lokale inspectiekopie. De operationele modules blijven eigenaar van hun data. */
internal interface SnapshotRepository {
    /** Tijdstip, kolomvolgorde en verwijzingen, of null als de kopie ontbreekt. */
    fun catalog(): Snapshot?

    /** Pagina vanaf 1, oplopend op id. Alle opgegeven sleutels moeten exact overeenkomen. */
    fun search(query: PageQuery): TablePage?
}
