package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors

class ReadingQueueTest {
    @Test fun ownCollectionComesFirst() {
        val queue = ReadingQueue(listOf(listOf(1L),listOf(2L,3L,4L)))
        assertEquals(1L, queue.next(0))
        assertEquals(2L, queue.next(0))
        assertEquals(3L, queue.next(1))
        assertEquals(4L, queue.next(0))
        assertNull(queue.next(1))
    }

    @Test fun sevenReadersProcessEveryDocumentOnce() {
        val ids = (1L..250L).toList()
        val queue = ReadingQueue(ids.chunked(36))
        val seen = ConcurrentLinkedQueue<Long>()
        Executors.newVirtualThreadPerTaskExecutor().use { workers ->
            repeat(7) { index ->
                workers.execute { generateSequence { queue.next(index) }.forEach { seen.add(it) } }
            }
        }
        assertEquals(ids, seen.sorted())
    }

    @Test fun sevenReadersShareOneLimitAndResumeFromCommittedDocuments() {
        val ids = (1L..250L).toList()
        val queue = ReadingQueue(ids.chunked(36), limit = 100)
        val attempts = ConcurrentLinkedQueue<Long>()
        Executors.newVirtualThreadPerTaskExecutor().use { workers ->
            repeat(7) { index ->
                workers.execute { generateSequence { queue.next(index) }.forEach { attempts.add(it) } }
            }
        }
        assertEquals(100, attempts.size)
        assertEquals(100, attempts.distinct().size)
        assertTrue(queue.reachedLimit())
        val committed = attempts.take(99).toSet()
        val next = ReadingQueue(listOf(ids.filterNot(committed::contains)), limit = 151)
        val remaining = generateSequence { next.next(0) }.toList()
        assertEquals(ids, (remaining + committed).sorted())
        assertFalse(next.reachedLimit())
    }

    @Test fun zeroAndNegativeLimitsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { ReadingQueue(listOf(listOf(1L)), 0) }
        assertThrows(IllegalArgumentException::class.java) { ReadingQueue(listOf(listOf(1L)), -1) }
    }
}
