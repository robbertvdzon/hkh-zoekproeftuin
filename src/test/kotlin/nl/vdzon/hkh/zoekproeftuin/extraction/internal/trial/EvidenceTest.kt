package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*

class EvidenceTest {
    @Test fun onlyValidCodesAndCompleteAttributesPass() {
        val evidence = Evidence(mapOf("title" to "Jan is bakker"))
        val person = NamedEntity("p", "E358", "Jan", listOf("Jan"))
        val job = Assertion("@beroep", "Jan is bakker", mapOf("p" to "persoon"), listOf("Jan is bakker"), "bakker")
        fun check(fact: Assertion) = evidence.check(
            Reading(1, "Jan", "Jan is bakker", listOf(person), listOf(fact)), mapOf("E358" to "E358"))
        check(job)
        check(job.copy(type = "Beroepskeuze"))
        for (invalid in listOf(job.copy(value = " "), job.copy(type = "E358"), job.copy(type = "G999"),
            job.copy(type = "Kenmerk"), job.copy(quotes = emptyList()))) {
            assertThrows(IllegalArgumentException::class.java) { check(invalid) }
        }
    }

    @Test fun splitNameUsesTwoRealFields() {
        val fields = mapOf("first_names" to "Jan", "surname" to "de Wit", "title" to "Jan in beeld")
        val proof = Evidence(fields).checkQuotes(listOf("Jan de Wit"))
        assertEquals("volledig", proof.status)
        assertEquals(listOf("first_names", "surname"), proof.passages.map { it.column_name })
        proof.passages.forEach { assertEquals(it.quote, fields.getValue(it.column_name).substring(it.start,it.end)) }
    }

    @Test fun ambiguityAndMissingTextNeverGetInventedOffsets() {
        val reader = Evidence(mapOf("ocr" to "📷 Jan ziet Jan", "town" to "A", "other" to "A"))
        assertEquals("ontbreekt", reader.checkQuotes(listOf("Jan","A","Piet")).status)
        val partial = reader.checkQuotes(listOf("Jan ziet", "Piet"))
        assertEquals("onvolledig", partial.status)
        assertEquals(3, partial.passages.single().start)
    }

    @Test fun onlyExactValidDatesGetADateColumn() {
        assertNull(exactDate("1910"))
        assertNull(exactDate("29-2-1900"))
        assertEquals("2000-02-29", exactDate("29 februari 2000").toString())
    }

    @Test fun overlappingEvidenceDoesNotDoubleCountNames() {
        val fields = mapOf("title" to "Jan en Janneke", "ocr" to "Jan zag Jan")
        val evidence = Evidence(fields)
        val proof = evidence.checkQuotes(listOf("Jan en Janneke","Jan zag","Jan zag Jan"))
        assertEquals(3, verifiedMentions("Jan",proof))
        assertNull(verifiedMentions("Jan de Wit",proof))
        assertNull(reviewReason("volledig","hoog",false))
        assertEquals("bewijs ontbreekt, zekerheid laag, nieuw typevoorstel, modaliteit onzeker",
            reviewReason("ontbreekt","laag",true,"onzeker"))
    }

    @Test fun equalPlacesNeedTheCorrectDateAndEvent() {
        val reader = Evidence(mapOf("birth_place" to "Lentedorp","death_place" to "Lentedorp",
            "birth_date" to "1910","death_date" to "1990"))
        val person = NamedEntity("p","E358","Jan",listOf("Lentedorp"))
        fun claim(type: String,date: String) = Assertion(type,"Jan in Lentedorp",
            mapOf("p" to "persoon"),listOf(date,"Lentedorp"),time=date)
        val facts = listOf(claim("G078","1910"),claim("G164","1990"),claim("G164","1910"))
        val result = reader.check(Reading(1,"Jan","Jan",listOf(person),facts),
            listOf("E358","G078","G164").associateWith { it })
        assertEquals("birth_place", result.claimProof[0].passages.last().column_name)
        assertEquals("death_place", result.claimProof[1].passages.last().column_name)
        assertEquals("onvolledig",result.claimProof[2].status)
        assertEquals("ontbreekt",result.proof.getValue(person.quotes).status)
    }
}
