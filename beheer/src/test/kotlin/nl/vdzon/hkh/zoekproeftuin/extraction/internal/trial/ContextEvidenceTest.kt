package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ContextEvidenceTest {
    private val person = NamedEntity("p", "E358", "Testnaam", listOf("Testnaam"))
    private val sentence = "Testnaam werd hier geboren."
    private val claim = Assertion("G078", sentence, mapOf("p" to "persoon"), listOf(sentence))
    private val reading = Reading(1, "Kort", "Lang", listOf(person), listOf(claim))
    private val fields = mapOf("ocr" to "Testnaam verhuisde. $sentence")

    private fun proof(input: Reading) = Evidence(fields).check(input, mapOf("E358" to "Persoon", "G078" to "Geboorte"))
        .entityProof.getValue("p")

    @Test
    fun onlyOwnUniqueContext() {
        assertEquals(sentence, proof(reading).passages.single().quote)
        val namesakes = reading.copy(entities = listOf(person, person.copy(key = "ander")))
        assertEquals("ontbreekt", proof(namesakes).status)
        val another = claim.copy(quotes = listOf("Testnaam verhuisde."))
        assertEquals("ontbreekt", proof(reading.copy(claims = listOf(claim, another))).status)
    }

    @Test
    fun repeatedStreetOnlyIdentifiesTheParticipatingPhoto() {
        val title = "Voorbeeldstraat"
        val fields = mapOf("title" to title, "street" to title, "place" to "Voorbeelddorp")
        val photo = NamedEntity("foto", "E144", title, listOf(title))
        val at = Assertion("R030", "Opname in het dorp", mapOf("foto" to "foto"), listOf(title, "Voorbeelddorp"))
        val types = mapOf("E144" to "Foto", "R030" to "Locatie", "E358" to "Persoon")
        val input = reading.copy(entities = listOf(photo, person), claims = listOf(at,
            at.copy(roles = mapOf("p" to "persoon")), at.copy(quotes = listOf(title, "Onbekend"))))
        val checked = Evidence(fields).check(input, types)
        assertEquals("title", checked.entityProof.getValue("foto").passages.single().column_name)
        assertEquals(listOf("volledig", "onvolledig", "onvolledig"), checked.claimProof.map { it.status })
        val ambiguous = input.copy(entities = listOf(photo, person.copy(name = title)))
        assertEquals("ontbreekt", Evidence(fields).check(ambiguous, types).entityProof.getValue("foto").status)
    }

    @Test
    fun identicalCatalogueLabelsHaveOneLiteralLocation() {
        val label = "Voorbeeldkasteel"
        val fields = mapOf("theme" to label, "title" to label)
        val proof = Evidence(fields).checkQuotes(listOf(label))
        assertEquals("volledig", proof.status)
        assertEquals(LocatedQuote("title", 0, label.length, label), proof.passages.single())
        assertEquals("onvolledig", Evidence(fields).checkQuotes(listOf(label, "Anders")).status)
        val ambiguous = Evidence(fields + ("place" to label))
        assertEquals("ontbreekt", ambiguous.checkQuotes(listOf(label)).status)
    }
}
