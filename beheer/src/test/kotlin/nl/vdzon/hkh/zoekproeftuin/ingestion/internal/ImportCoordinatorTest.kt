package nl.vdzon.hkh.zoekproeftuin.ingestion.internal

import nl.vdzon.hkh.zoekproeftuin.extraction.DocumentExtraction
import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.database.JobRepository
import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model.CollectionStatus
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import java.util.concurrent.ConcurrentHashMap

class ImportCoordinatorTest {
    private val sources = mock(TrialSources::class.java)
    private val jobs = mock(JobRepository::class.java)
    private val reader = mock(DocumentExtraction::class.java)
    private val service = ImportCoordinator(sources, reader, jobs)
    private val signal: () -> Boolean = { false }
    init {
        `when`(jobs.lock()).thenReturn(AutoCloseable {})
        `when`(jobs.begin(anyLong(), anyBoolean())).thenReturn(true)
        `when`(jobs.pending()).thenReturn((1L..14L).toSet())
    }
    private val current = TrialDocument(3L, "archief", "001", "Zaal", mapOf("ocr" to "Lentewind"))

    @Test
    fun `hervatten slaat gekozen en intussen vervangen versies over`() {
        val done = ConcurrentHashMap.newKeySet<Long>()
        done.add(1L)
        `when`(jobs.pending()).thenAnswer { setOf(1L,2L,3L) - done }
        `when`(jobs.counts()).thenAnswer { mapOf("archief" to CollectionStatus(done.size, 2)) }
        `when`(reader.completed()).thenAnswer { done.toSet() }
        `when`(sources.current("archief")).thenReturn(listOf(1L, 2L, 3L))
        `when`(sources.findCurrent(2L)).thenReturn(null)
        `when`(sources.findCurrent(3L)).thenReturn(current)
        `when`(reader.read(eq(current) ?: current, eq("Codex") ?: "", anySignal())).thenAnswer { done.add(3L); null }

        service.start(limit = 1)
        awaitStop()
        assertEquals("PAUSED",service.progress().state)
        verify(reader, never()).read(anyDoc(), anyString(), anySignal())

        `when`(sources.current("archief")).thenReturn(listOf(1L,3L))
        service.start(limit = 1)
        awaitStop()
        assertEquals("DONE",service.progress().state)
        verify(reader).read(eq(current) ?: current, eq("Codex") ?: "", anySignal())
        verify(reader, atLeastOnce()).completed()
        verify(sources, never()).findCurrent(1L)
    }

    @Test
    fun `oude versie kan ook handmatig niet worden gelezen`() {
        `when`(sources.findCurrent(2L)).thenReturn(null)
        assertThrows(IllegalArgumentException::class.java) { service.readOne(2L,"Codex") }
        verify(reader, never()).read(anyDoc(), anyString(), anySignal())
    }

    @Test
    fun `veertien lezers delen dezelfde rij en verwerken elk document eenmaal`() {
        val ids = (1L..14L).toList()
        val seen = java.util.concurrent.ConcurrentLinkedQueue<Long>()
        val ready = java.util.concurrent.CountDownLatch(14)
        val release = java.util.concurrent.CountDownLatch(1)
        `when`(sources.current("archief")).thenReturn(ids)
        for (id in ids) {
            val doc = current.copy(id=id)
            `when`(sources.findCurrent(id)).thenReturn(doc)
            `when`(reader.read(eq(doc) ?: doc, eq("Codex") ?: "", anySignal())).thenAnswer {
                seen.add(doc.id)
                ready.countDown()
                release.await(10, java.util.concurrent.TimeUnit.SECONDS)
                null
            }
        }
        assertThrows(IllegalArgumentException::class.java) { service.start(readers=15) }
        try {
            service.start(readers=14)
            org.junit.jupiter.api.Assertions.assertTrue(ready.await(5, java.util.concurrent.TimeUnit.SECONDS))
            service.start(readers=7)
        } finally {
            release.countDown()
        }
        awaitStop()
        assertEquals(ids,seen.sorted())
    }

    @Test
    fun `alle lezers blijven binnen de gekozen collectie ook als de rij leeg is`() {
        val article = current.copy(collection = "artikelen")
        `when`(sources.current("artikelen")).thenReturn(listOf(3L))
        `when`(sources.current("archief")).thenReturn(listOf(4L))
        `when`(sources.findCurrent(3L)).thenReturn(article)
        assertThrows(IllegalArgumentException::class.java) { service.start(collection = "onbekend") }
        service.start(limit = 100, readers = 14, collection = "artikelen")
        awaitStop()
        verify(reader).read(eq(article) ?: article, eq("Codex") ?: "", anySignal())
        verify(sources, never()).findCurrent(4L)
    }

    private fun anySignal(): () -> Boolean = any<() -> Boolean>() ?: signal
    private fun anyDoc(): TrialDocument = any<TrialDocument>() ?: current

    private fun awaitStop() {
        repeat(300) {
            if (service.progress().state != "RUNNING") return
            Thread.sleep(10)
        }
        error("Wachtrij bleef actief")
    }
}
