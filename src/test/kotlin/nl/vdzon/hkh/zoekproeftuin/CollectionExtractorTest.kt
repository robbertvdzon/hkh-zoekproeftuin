package nl.vdzon.hkh.zoekproeftuin

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.collections.CollectionExtractor
import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class CollectionExtractorTest {
    private fun types(collection: String, vararg fields: Pair<String, String>): Set<String> {
        val source = PublicSource("test/1", "", fields.toMap(), collection)
        return CollectionExtractor.forCollection(collection).extractMetadata(source).map { it.name }.toSet()
    }

    @Test
    fun `iedere collectie heeft een eigen opdracht en onbekende collecties stoppen`() {
        val names = listOf("archief","artikelen","beeldbank","bidprent","library","objecten","transcripties")
        val prompts = names.map { CollectionExtractor.forCollection(it).instructions() }
        assertEquals(7, prompts.filter { it.isNotBlank() }.distinct().size)
        assertThrows(NoSuchElementException::class.java) { CollectionExtractor.forCollection("onbekend") }
    }

    @Test
    fun `partijen bij een hypotheek krijgen geen kooprol`() {
        val party = "7:Koper(s) of geldnemer(s)" to "Noor Voorbeeld"
        val kind = "3:Transactiesoort"
        assertEquals(setOf("Persoon","Akte","Verkoop","Koopt"),
            types("transcripties", party, kind to "(Ver-)koopakte"))
        assertEquals(setOf("Persoon","Akte","Hypotheekvestiging"),
            types("transcripties", party, kind to "Custing- of termijnbrief (hypotheek)"))
        assertTrue(types("transcripties", party).isEmpty())
    }

    @Test
    fun `auteursrollen en documentsoorten hebben apart bewijs`() {
        assertEquals(setOf("Krantenartikel","Krant"), types("archief","3:Type publicatie" to "Krantenartikel"))
        assertEquals(setOf("Geschreven door","Organisatie","Publicatie"),
            types("artikelen","7:Auteur(s)" to "Redactie Voorbeeld","8:Verschijningsjaar" to "1980"))
        assertEquals(setOf("Boek","Geschreven door","Persoon"),
            types("library","22:Medium" to "Boek","7:Auteur(s)" to "Voorbeeld, Noor"))
    }

    @Test
    fun `onbekende fotograaf, materiaal en ongeldige datum leveren geen verzonnen feiten`() {
        assertEquals(setOf("Afbeelding"), types("beeldbank","7:Fotograaf" to "onbekend"))
        assertEquals(setOf("Voorwerp"), types("objecten","9:Materiaal" to "hout"))
        assertEquals(setOf("Overlijden"), types("bidprent","8:Geboren op" to "31-02-1900","22:Overleden op" to "1980"))
    }
}
