package nl.vdzon.hkh.zoekproeftuin.source.internal

import nl.vdzon.hkh.zoekproeftuin.source.PublicSources
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.SourceRepository
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceQuery
import org.springframework.stereotype.Service

@Service
internal class PublicSourcesService(private val repository: SourceRepository) : PublicSources {
    override fun search(query: SourceQuery) = repository.search(query)

    override fun contexts(ids: Set<String>) = repository.contexts(ids)

    override fun titles(ids: Set<String>) = repository.titles(ids)

    override fun eligibleIds(excluded: Set<String>) = repository.eligibleIds(excluded)

    override fun findPublicText(id: String, separateFields: Boolean) =
        repository.findPublicText(id, separateFields)
}
