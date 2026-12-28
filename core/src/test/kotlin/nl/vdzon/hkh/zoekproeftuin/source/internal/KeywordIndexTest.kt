package nl.vdzon.hkh.zoekproeftuin.source.internal

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class KeywordIndexTest {
    @Test fun `zeldzaamheid lengte en herhaling tellen mee`() {
        val index = KeywordIndex(mapOf(1L to "zaal", 2L to "zaal zaal", 3L to "zaal met een tuin", 4L to "molen"))
        val hits = index.search(listOf("zaal", "molen"))
        assertEquals(listOf(4L, 2L, 1L, 3L), hits.map { it.documentId })
        assertEquals(hits, index.search(listOf("ZAAL", "molen", "zaal")))
        assertTrue(hits.all { it.matchedTerms == 1 })
    }

    @Test fun `alleen geldige datums krijgen een maandnaam`() {
        val index = KeywordIndex(mapOf(1L to "FC’20 29-02-1904", 2L to "31-02-1904"))
        assertEquals(1L, index.search(listOf("februari")).single().documentId)
        assertEquals(3, index.search(listOf("fc20", "februari", "1904")).first().matchedTerms)
    }

    @Test fun `maximaal vijftig met stabiele volgorde`() {
        val index = KeywordIndex((70L downTo 1L).associateWith { "zaal" })
        assertEquals((1L..50L).toList(), index.search(listOf("zaal")).map { it.documentId })
        assertTrue(index.search(emptyList()).isEmpty())
        assertTrue(index.search(listOf("brug")).isEmpty())
    }
}
