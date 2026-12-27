package nl.vdzon.hkh.zoekproeftuin.source.internal.database

import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument

/** Alleen vrijgegeven velden. De laatste versie per nummer bepaalt de zoekresultaten. */
internal interface PublicDocumentRepository {
    fun current(collection: String): List<Long>
    fun find(id: Long): TrialDocument?
    fun search(query: String, offset: Int = 0): List<TrialDocument>
}
