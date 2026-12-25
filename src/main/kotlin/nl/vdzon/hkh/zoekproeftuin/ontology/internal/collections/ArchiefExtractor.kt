package nl.vdzon.hkh.zoekproeftuin.ontology.internal.collections

import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource

internal object ArchiefExtractor : CollectionExtractor {
    override val collection = "archief"

    override fun extractMetadata(source: PublicSource) = source.metadata {
        contributor("7:Auteur(s)", "Geschreven door")
        contributor("9:Uitgever", "Uitgegeven door")
        entity("25:Plaats", "Plaats")
        val field = "3:Type publicatie"
        val type = value(field)?.lowercase().orEmpty()
        when {
            type == "krantenartikel" -> {
                entity(field, "Krantenartikel")
                entity(field, "Krant")
            }
            type == "akte" || type.endsWith(" akte") -> entity(field, "Akte")
        }
    }
}
