package nl.vdzon.hkh.zoekproeftuin.ontology.internal.collections

import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource

internal object ObjectExtractor : CollectionExtractor {
    override val collection = "objecten"

    override fun extractMetadata(source: PublicSource) = source.metadata {
        contributor("7:Gemaakt door", "Gemaakt door")
        collectionType("Voorwerp")
    }
}
