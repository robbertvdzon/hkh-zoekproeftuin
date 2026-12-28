package nl.vdzon.hkh.zoekproeftuin.ingestion.internal

import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ArchivePlanTest {
    private val counts = mapOf("a" to CollectionStatus(2, 2), "b" to CollectionStatus(3, 5))
    private val state = Progress("PAUSED", 5, 200, 0, counts, null)

    @Test
    fun selectionOrder() {
        assertEquals(Batch(2, "b"), ArchivePlan.next(state, listOf("a","b"), 7, 10, false))
        assertEquals(0, ArchivePlan.next(state, listOf("a"), 7, 10, false).limit)
    }

    @Test
    fun manualReviewIsNeverScheduled() {
        val review = state.copy(collections = mapOf("b" to CollectionStatus(3, 5, review = 2)))
        val batch = ArchivePlan.next(review, listOf("b"), 14, 10, false)
        assertEquals(0, batch.limit)
        assertEquals("handmatige controle nodig", batch.stop)
    }

    @Test
    fun budgetAndRetry() {
        fun plan(room: Int, progress: Progress = state, retry: Boolean = false) =
            ArchivePlan.next(progress, emptyList(), 14, room, retry)
        assertEquals(100, plan(2).limit)
        assertEquals(14, plan(1).limit)
        assertEquals(0, plan(0).limit)
        val failed = state.copy(issue = "Codex heeft geen antwoord gegeven")
        assertEquals(Batch(1, retry = true), plan(10, failed))
        assertEquals(0, plan(10, failed, true).limit)
        assertEquals(0, plan(10, state.copy(failed = 11)).limit)
    }
}
