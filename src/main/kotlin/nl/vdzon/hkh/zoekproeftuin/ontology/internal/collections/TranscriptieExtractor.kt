package nl.vdzon.hkh.zoekproeftuin.ontology.internal.collections

import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource

internal object TranscriptieExtractor : CollectionExtractor {
    override val collection = "transcripties"

    override fun extractMetadata(source: PublicSource) = source.metadata {
        val field = "3:Transactiesoort"
        when (value(field)) {
            "(Ver-)koopakte" -> {
                entity(field, "Akte")
                event(field, "Verkoop")
                contributor("7:Koper(s) of geldnemer(s)", "Koopt")
                contributor("8:Verkoper(s) of geldgever(s)", "Verkoopt")
            }
            "Custing- of termijnbrief (hypotheek)" -> {
                entity(field, "Akte")
                event(field, "Hypotheekvestiging")
                identifyParties("7:Koper(s) of geldnemer(s)")
                identifyParties("8:Verkoper(s) of geldgever(s)")
            }
            "Volmacht (procuratie)" -> entity(field, "Akte")
        }
    }
}
