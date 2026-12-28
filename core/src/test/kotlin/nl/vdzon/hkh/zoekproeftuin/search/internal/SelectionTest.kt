package nl.vdzon.hkh.zoekproeftuin.search.internal

import nl.vdzon.hkh.zoekproeftuin.search.model.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class SelectionTest {
    private fun select(vararg scores: Double, fuzzy: Double = 0.0): List<Long>? {
        val hits = scores.mapIndexed { i, score -> Hit(i.toLong(), score, "") }
        val routes = listOf(Ranking("vector", hits), Ranking("fuzzy", hits.map { it.copy(score = fuzzy) }))
        return shortlist(Ranking("combined", fuse(routes)), routes, 2)
    }

    @Test fun `hoge positie garandeert geen sterke treffer`() {
        assertEquals(emptyList<Long>(), select(0.34, fuzzy = 2.0))
        assertEquals(emptyList<Long>(), select(0.49, fuzzy = 1.29))
        assertEquals(listOf(0L), select(0.35, fuzzy = 1.30))
    }

    @Test fun `afstand tot de beste passage telt ook bij een hoge score`() {
        assertEquals(listOf(0L, 1L), select(0.70, 0.63, 0.61))
        assertEquals(10, select(*DoubleArray(12) { 0.5 })?.size)
    }

    @Test fun `een storing is geen negatieve uitkomst`() {
        val unavailable = Ranking("vector", emptyList(), issue = "offline")
        assertNull(shortlist(Ranking("combined", emptyList()), listOf(unavailable), 1))
    }
}
