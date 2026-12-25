package nl.vdzon.hkh.zoekproeftuin.ontology.internal.collections

import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource

internal object ArtikelExtractor : CollectionExtractor {
    override val collection = "artikelen"

    override fun extractMetadata(source: PublicSource) = source.metadata {
        contributor("7:Auteur(s)", "Geschreven door")
        datedEvent("8:Verschijningsjaar", "Publicatie")
        entity("22:Medium", "Artikel")
        relation("22:Medium", "Gepubliceerd in")
        contributor("24:Uitgever", "Uitgegeven door")
    }
}
