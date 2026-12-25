package nl.vdzon.hkh.zoekproeftuin.ontology.internal.collections

import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource

internal object BidprentExtractor : CollectionExtractor {
    override val collection = "bidprent"

    override fun extractMetadata(source: PublicSource) = source.metadata {
        entity("5:Achternaam overledene", "Persoon")
        datedEvent("8:Geboren op", "Geboorte")
        datedEvent("22:Overleden op", "Overlijden")
        entity("6:Geboren te", "Plaats")
        relation("6:Geboren te", "Geboren in")
        entity("23:Overleden te", "Plaats")
        relation("23:Overleden te", "Overleden in")
        if (value("11:Voorna(a)m(en) echtgeno(o)t(e)") != null) {
            relation("28:Achternaam echtgeno(o)t(e)", "Gehuwd met")
        }
    }
}
