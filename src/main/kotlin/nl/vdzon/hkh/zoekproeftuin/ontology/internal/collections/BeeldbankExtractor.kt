package nl.vdzon.hkh.zoekproeftuin.ontology.internal.collections

import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource

internal object BeeldbankExtractor : CollectionExtractor {
    override val collection = "beeldbank"

    override fun extractMetadata(source: PublicSource) = source.metadata {
        contributor("7:Fotograaf", "Gefotografeerd door")
        entity("12:Plaats/dorp", "Plaats")
        entity("13:Buurtschap/wijk", "Wijk")
        entity("14:Straatnaam", "Straat")
        collectionType("Afbeelding")
    }
}
