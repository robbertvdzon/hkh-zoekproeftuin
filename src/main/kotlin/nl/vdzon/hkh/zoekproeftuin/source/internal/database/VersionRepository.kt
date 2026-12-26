package nl.vdzon.hkh.zoekproeftuin.source.internal.database

import nl.vdzon.hkh.zoekproeftuin.source.model.*

internal interface VersionRepository {
    /** Vergrendel deze sleutel tot commit, ook bij een eerste import. */
    fun lock(collection: String, number: String)

    /** Recentste geslaagde import, of null. */
    fun latest(collection: String, number: String): SourceVersion?

    /** Historische of actuele versie op versienummer, of null. */
    fun read(id: Long): SourceVersion?

    /** Voeg toe zonder een eerdere versie te wijzigen. PostgreSQL kent de ID toe. */
    fun append(version: SourceVersion): SourceVersion

    /** Eén pagina actuele bronsleutels op collectie en nummer. */
    fun search(query: SourceQuery): List<SourceHit>
}
