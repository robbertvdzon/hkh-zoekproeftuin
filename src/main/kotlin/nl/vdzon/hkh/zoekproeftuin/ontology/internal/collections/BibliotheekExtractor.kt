package nl.vdzon.hkh.zoekproeftuin.ontology.internal.collections

import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource

internal object BibliotheekExtractor : CollectionExtractor {
    override val collection = "library"

    override fun extractMetadata(source: PublicSource) = source.metadata {
        contributor("7:Auteur(s)", "Geschreven door")
        contributor("9:Uitgever", "Uitgegeven door")
        datedEvent("8:Verschijningsjaar", "Publicatie")
        when (value("22:Medium")?.lowercase()) {
            "boek" -> entity("22:Medium", "Boek")
            "tijdschrift" -> entity("22:Medium", "Tijdschrift")
            "brochure" -> entity("22:Medium", "Publicatie")
        }
    }
}
