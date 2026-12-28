package nl.vdzon.hkh.zoekproeftuin.archive.internal.database

import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.model.*

internal interface SnapshotRepository {
    /** Houd dezelfde leestransactie vast voor de lijst en de bijbehorende fragmenten. */
    fun readSnapshot(consume: (SnapshotReader) -> Unit)
}

internal interface SnapshotReader {
    /** Alleen bronnen met een opgeslagen lezing, met hun versiekenmerken. */
    fun completed(): Map<String, Revision>
    /** Lees tekst, entiteiten, feiten en alle vindplaatsen binnen dezelfde momentopname. */
    fun read(id: String, revision: Revision): Snapshot
}

internal interface ImportRepository {
    /** Versiekenmerken van reeds geïmporteerde bronnen. */
    fun revisions(): Map<String, Revision>
    /** Vervang alle rijen van de aangeleverde bronnen binnen de aanroepende transactie. */
    fun replace(sources: List<Snapshot>)
}
