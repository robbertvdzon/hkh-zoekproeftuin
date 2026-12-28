package nl.vdzon.hkh.zoekproeftuin.archive.internal.database

import nl.vdzon.hkh.zoekproeftuin.archive.model.*

internal interface DocumentRepository {
    /** Eén pagina uit de broncatalogus met het aantal feiten per bron. */
    fun documents(query: Search): List<DocumentEntry>

    /** Alle feiten met hun onderwerp en doel binnen deze bron. */
    fun facts(document: String): List<Fact>

    /** Zoek op genormaliseerde knoopnamen per type. Geef de gedeelde namen als uitleg. */
    fun related(document: String, offset: Int, limit: Int): List<RelatedDocument>
}
