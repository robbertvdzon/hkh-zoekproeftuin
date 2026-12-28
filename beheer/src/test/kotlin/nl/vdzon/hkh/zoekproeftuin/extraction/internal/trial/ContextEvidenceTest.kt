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
}
