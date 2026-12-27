package nl.vdzon.hkh.zoekserver

import nl.vdzon.hkh.zoekproeftuin.article.internal.*
import nl.vdzon.hkh.zoekproeftuin.article.internal.database.impl.FileSessions
import nl.vdzon.hkh.zoekproeftuin.article.internal.model.Reading
import nl.vdzon.hkh.zoekproeftuin.article.model.*
import nl.vdzon.hkh.zoekproeftuin.openrouter.RouterStream
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tools.jackson.databind.json.JsonMapper
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.*

class SessionTest {
    @TempDir lateinit var dir: Path
    private val json = JsonMapper.builder().findAndAddModules().build()
    private fun store() = FileSessions(json,dir.toString())
    private val request = Request(UUID.randomUUID(),"Zaal",false,null,null,null)

    @Test
    fun `herstart hervat zonder browser en een tweede lezer herhaalt geen modelwerk`() {
        val calls = mutableListOf<String>()
        val model = object : RouterStream {
            override fun lines(instructions: String, input: String, maxTokens: Int, receive: (String) -> Unit) =
                java.math.BigDecimal.ONE.also { calls.add(input); receive(input) }
        }
        store().save(request.id,"request",request)
        CheckpointRouter(model,store(),request.id).lines("prompt","een",30) {}
        val started = CountDownLatch(1)
        val jobs = AnswerJobs(store()) { job,send ->
            started.countDown()
            val router = CheckpointRouter(model,store(),job.id)
            for (input in listOf("een","twee")) router.lines("prompt",input,30) { send(Update("fact",it)) }
        }
        try {
            jobs.restart()
            assertTrue(started.await(5,TimeUnit.SECONDS))
            repeat(2) {
                val updates = mutableListOf<Update>()
                assertTrue(jobs.follow(request,updates::add))
                assertEquals(listOf(true,"een","twee",true),updates.map { it.data })
            }
            assertTrue(store().pending().isEmpty())
            assertEquals(listOf("een","twee"),calls)
            assertThrows(IllegalArgumentException::class.java) { jobs.follow(request.copy(question="Anders")) {} }
        } finally { jobs.stop() }
    }

    @Test
    fun `alleen letterlijk bewijs met een positief oordeel komt in het gesprek`() {
        val reading = Reading("Zaal",Topics.resolve("Zaal",emptyList(),true),QuestionPlan(false),
            listOf(1),emptyList(),paragraphs=listOf(Paragraph("De zaal.",emptyList())))
        val replies = listOf("""
            {"bron":1,"antwoord":"De zaal opende in mei.","citaat":"De zaal opende in mei."}
            {"bron":1,"antwoord":"Het was op maandag.","citaat":"De zaal opende in mei."}
            {"bron":1,"antwoord":"Er waren bloemen.","citaat":"Er waren bloemen."}
        ""","""{"nummer":1,"gedekt":true}{"nummer":2,"gedekt":false}""").iterator()
        val model = object : RouterStream {
            override fun lines(instructions: String, input: String, maxTokens: Int, receive: (String) -> Unit) =
                java.math.BigDecimal.ZERO.also { receive(replies.next()) }
        }
        val doc = TrialDocument(1,"test","1","Zaal",mapOf("ocr" to "De zaal opende in mei."))
        val turn = Research("Zaal",listOf(doc),model,json,{}).discuss(reading,"Klopt mei?")
        assertEquals("De zaal opende in mei.",turn.replies.single().text)
        val key = RecentReadings(store()).remember(reading.copy(conversation=listOf(turn)))
        val saved = RecentReadings(store()).lookup(key,"Zaal")!!
        assertEquals(turn,saved.conversation.single())
        assertEquals(reading.paragraphs,saved.paragraphs)
    }
}
