package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import nl.vdzon.hkh.zoekproeftuin.ontology.Types
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.TypeRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.model.*
import nl.vdzon.hkh.zoekproeftuin.ontology.model.ArchiveType
import org.springframework.stereotype.Service

@Service
internal class TypeSearch(private val repository: TypeRepository) : Types {
    override fun search(query: TypeQuery): List<ArchiveType> {
        require(query.offset >= 0 && query.limit in 1..100)
        return repository.types().filter { type ->
            type.name.contains(query.text, true) || type.aliases.any { it.contains(query.text, true) }
        }.drop(query.offset).take(query.limit)
    }
}
