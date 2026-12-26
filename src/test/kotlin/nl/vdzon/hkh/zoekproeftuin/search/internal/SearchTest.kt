package nl.vdzon.hkh.zoekproeftuin.search.internal

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import nl.vdzon.hkh.zoekproeftuin.search.model.*
import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence

class SearchTest {
    @Test fun `twee routes winnen van een enkele hoge score`() {
        val a = Hit(1, 200.0, "")
        val b = Hit(2, 1.0, "")
        val hits = fuse(listOf(Ranking("exact", listOf(a,a,b)), Ranking("graph", listOf(b)),
            Ranking("vector", listOf(a), issue = "offline")))
        assertEquals(listOf(2L,1L), hits.map { it.documentId })
        assertEquals(1.0/62 + 1.0/61, hits.first().score)
    }

    @Test fun `een herhaalde verbinding telt maar eenmaal`() {
        val row = GraphEvidence(1, 2, "VV ’20", 3, "Club werd kampioen")
        assertEquals(3.0, rankGraph(listOf(row,row), words("Wie werd kampioen bij VV20?")).single().score)
        assertTrue(rankGraph(listOf(row), listOf("onbekend")).isEmpty())
    }

    @Test fun `toon de originele schrijfwijze diep in de tekst`() {
        assertTrue(snippet(listOf("a".repeat(900) + "VV ’20"), listOf("vv20")).contains("VV ’20"))
    }
}
