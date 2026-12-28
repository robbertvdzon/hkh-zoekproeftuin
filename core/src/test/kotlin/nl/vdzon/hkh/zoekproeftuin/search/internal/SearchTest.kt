package nl.vdzon.hkh.zoekproeftuin.search.internal

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import nl.vdzon.hkh.zoekproeftuin.search.model.*
import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence

class SearchTest {
    @Test fun `alleen verschillende exacte zoekwoorden geven extra gewicht`() {
        val a = Hit(1, 2.0, "", matchedTerms = 2)
        val b = Hit(2, 1.0, "", matchedTerms = 1)
        val results = fuse(listOf(Ranking("exact", listOf(a,b)), Ranking("fuzzy", listOf(a))))
        assertEquals(1.0 + 1.0 / 6, results.first().score)
        assertEquals(1.0 / 7, results.last().score)
    }

    @Test fun `extra bron volgt alleen via dezelfde knoop en toont eigen passage`() {
        val rows = listOf(
            GraphEvidence(1, 21, "De Brug", 101, "De Brug werd kampioen"),
            GraphEvidence(2, 21, "De Brug", 102, "De Brug verhuisde"),
            GraphEvidence(2, 22, "Noor", 103, "Noor was voorzitter"),
            GraphEvidence(3, 22, "Noor", 104, "Noor verhuisde"),
            GraphEvidence(4, 23, "De Brug", 105, "Gelijknamige vereniging")
        )
        val hits = rankGraph(rows + rows, listOf("kampioen"))
        assertEquals(listOf(1L, 2L), hits.map { it.documentId })
        assertEquals(0.5, hits.last().score)
        assertEquals("De Brug verhuisde", hits.last().passage)
        assertTrue(hits.last().reason.contains("document 1"))
        assertEquals(21L, hits.last().nodeId)
        assertEquals(listOf(2L), hits.first().relatedDocumentIds)
        assertTrue(hits.last().relatedDocumentIds.isEmpty())
        assertTrue(rankGraph(rows, listOf("brug")).all { it.score == 2.0 })
    }

    @Test fun `gedeelde identiteit verandert de directe scores niet en geeft geen duplicaten`() {
        val rows = listOf(
            GraphEvidence(1, 21, "De Brug", 101, "De Brug werd kampioen in 1980"),
            GraphEvidence(2, 21, "De Brug", 102, "De Brug verhuisde"),
            GraphEvidence(3, 21, "De Brug", 103, "De Brug is kampioen")
        )
        val hits = rankGraph(rows, listOf("brug", "kampioen", "1980"))
        assertEquals(3, hits.size)
        assertEquals(2.0, hits.single { it.documentId == 2L }.score)
        assertEquals(listOf(2L, 3L), hits.first().relatedDocumentIds)
        assertEquals(3, rankGraph(rows, listOf("kampioen")).size)
    }

    @Test fun `twee routes winnen van een enkele hoge score`() {
        val a = Hit(1, 200.0, "")
        val b = Hit(2, 1.0, "")
        val hits = fuse(listOf(Ranking("exact", listOf(a,a,b)), Ranking("graph", listOf(b)),
            Ranking("vector", listOf(a), issue = "offline")))
        assertEquals(listOf(2L,1L), hits.map { it.documentId })
        assertEquals(1.0/7 + 1.0/6, hits.first().score)
    }

    @Test fun `een hoge vectorpositie wint van vier lage posities zonder graph als voorwaarde`() {
        val target = Hit(1, 0.8, "")
        val weak = Hit(2, 0.1, "")
        fun route(method: String, base: Long): Ranking {
            val others = (1..15).map { Hit(base + it, 1.0, "") }
            return Ranking(method, others + weak)
        }
        val vector = Ranking("vector", listOf(target) + route("vector", 100).hits)
        val hits = fuse(listOf(vector, route("exact", 200), route("graph", 300), route("fuzzy", 400)))
        assertEquals(1L, hits.first().documentId)
        assertEquals(0.25, hits.first().contributions.single().points)
        assertEquals(62, hits.size)
        assertTrue(hits.any { it.documentId == 2L })
    }

    @Test fun `een herhaalde verbinding telt maar eenmaal`() {
        val row = GraphEvidence(1, 2, "VV ’20", 3, "Club werd kampioen")
        assertEquals(3.0, rankGraph(listOf(row), words("Wie werd kampioen bij VV20?")).single().score)
        assertEquals(3.0, rankGraph(listOf(row,row), words("Wie werd kampioen bij VV20?")).single().score)
        assertTrue(rankGraph(listOf(row), listOf("onbekend")).isEmpty())
    }

    @Test fun `jaartallen blijven los van het vorige woord en clubnummers blijven vast`() {
        assertEquals(listOf("vv20", "1980"), words("VV ’20 in 1980"))
        assertEquals(listOf("kampioen", "2000"), words("kampioen 2000"))
    }

    @Test fun `fotodatering en publicatiejaar zijn afzonderlijke aanwijzingen`() {
        val fields = mapOf("photo_date" to "12-05-1942", "publication_year" to "1980", "ocr" to "119420")
        val years = yearFields(fields, listOf("foto", "1942", "1980", "2021"))
        assertEquals(mapOf("1942" to listOf("photo_date"), "1980" to listOf("publication_year"),
            "2021" to emptyList()), years)
    }

    @Test fun `toon de originele schrijfwijze diep in de tekst`() {
        assertTrue(snippet(listOf("a".repeat(900) + "VV ’20"), listOf("vv20")).contains("VV ’20"))
    }
}
