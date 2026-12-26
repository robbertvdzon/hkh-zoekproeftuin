package nl.vdzon.hkh.zoekproeftuin.ontology.internal.database

import nl.vdzon.hkh.zoekproeftuin.ontology.model.ArchiveType
import nl.vdzon.hkh.zoekproeftuin.ontology.model.TypeKind
import nl.vdzon.hkh.zoekproeftuin.ontology.model.TypeQuery

/** Alleen Flyway schrijft de versie van de gecontroleerde lijst. */
internal interface TypeRepository {
    /** Lees één hele lijst op naam en ID, inclusief alle zoektermen. */
    fun all(kind: TypeKind): List<ArchiveType>

    /** Lees één pagina. Zoek letterlijk zonder onderscheid in hoofdletters. */
    fun search(query: TypeQuery): List<ArchiveType>
}
