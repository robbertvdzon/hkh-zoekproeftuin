package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.TypeRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.model.TypeKind
import nl.vdzon.hkh.zoekproeftuin.ontology.model.TypeQuery
import org.springframework.stereotype.Service

@Service
internal class TypeCatalog(private val types: TypeRepository) : Ontology {
    override fun entityTypes() = types.all(TypeKind.E)
    override fun eventTypes() = types.all(TypeKind.G)
    override fun relationTypes() = types.all(TypeKind.R)
    override fun search(query: TypeQuery) = types.search(query)
}
