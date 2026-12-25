package nl.vdzon.hkh.zoekproeftuin.ontology.internal.collections

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.FieldHit
import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource

/** Een verwerkingswijze per collectie, met gedeelde typen en dezelfde bewijsregels. */
internal interface CollectionExtractor {
    val collection: String

    /** Lokale typekandidaten met kolom en waarde. Lege velden leveren geen treffer. */
    fun extractMetadata(source: PublicSource): List<FieldHit>

    /** Aanvulling op de gezamenlijke Terra-prompt, uitsluitend voor bronnen met vrije tekst. */
    fun instructions(): String =
        "\n" + requireNotNull(javaClass.getResource("/prompts/collections/$collection.txt")).readText()

    companion object {
        private val extractors by lazy {
            listOf(BidprentExtractor, BeeldbankExtractor, ArtikelExtractor, BibliotheekExtractor,
                ObjectExtractor, TranscriptieExtractor, ArchiefExtractor).associateBy { it.collection }
        }

        /** Een onbekende collectie stopt de verwerking vóór een betaalde aanvraag. */
        fun forCollection(name: String): CollectionExtractor = extractors.getValue(name)
    }
}
