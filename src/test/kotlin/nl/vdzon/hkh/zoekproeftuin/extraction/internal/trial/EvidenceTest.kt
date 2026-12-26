package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class EvidenceTest {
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
}
