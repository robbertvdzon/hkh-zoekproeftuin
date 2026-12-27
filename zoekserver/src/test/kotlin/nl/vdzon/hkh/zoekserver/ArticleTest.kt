package nl.vdzon.hkh.zoekserver

import nl.vdzon.hkh.zoekproeftuin.article.internal.Research
import nl.vdzon.hkh.zoekproeftuin.article.model.Update
import nl.vdzon.hkh.zoekproeftuin.openrouter.RouterStream
import nl.vdzon.hkh.zoekproeftuin.openrouter.internal.StreamingClient
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import tools.jackson.databind.ObjectMapper

class ArticleTest {
    private val json = ObjectMapper()
    private val doc = TrialDocument(7,"test","12","Club",mapOf("ocr" to "De club opende de zaal in 1911."))
    private val events = mutableListOf<Update>()

    private fun research(vararg batches: String): Research {
        val replies = batches.iterator()
        val fake = object : RouterStream {
            override fun lines(instructions: String, input: String, maxTokens: Int, receive: (String) -> Unit) {
                replies.next().lines().forEach(receive)
            }
        }
        return Research("Wanneer ging de zaal open?",listOf(doc),fake,json,events::add)
    }

    @Test
    fun `dezelfde bron telt eenmaal en een verzonnen citaat telt niet`() {
        val row = """{"bron":1,"citaat":"De club opende de zaal in 1911.","uitkomst":"bevestigd","antwoord":"In 1911."}"""
        research(listOf(row.replace("1911","1920"),row,row).joinToString("\n")).verify("In 1911.")
        assertEquals(listOf("check","verified"),events.map { it.event })
    }

    @Test
    fun `een eindjaar is geen bewijs voor een hele periode`() {
        val service = research()
        assertEquals("gedeeltelijk",service.compareYears("1910 tot 1911","1911","in 1911","bevestigd"))
        assertEquals("afwijkend",service.compareYears("1910 tot 1911","1909 tot 1911","1909 tot 1911","bevestigd"))
    }

    private val fact = """{"feit":"De zaal ging open.","bron":1,"citaat":"De club opende de zaal in 1911."}"""
    private val paragraph = """{"alinea":"De zaal ging open.","feiten":[1]}"""

    @Test
    fun `feiten verschijnen voor het concept en daarna de correctie en vragen`() {
        research(fact+"\n"+fact,paragraph,"""
            {"nummer":1,
            "tekst":"De zaal ging in 1911 open.","reden":"Voeg het jaar toe.","feiten":[1]}
            {"vragen":["Wie was erbij?"]}
        """).write()
        assertEquals(listOf("fact","paragraph","audit","revision","reviewed"),events.map { it.event })
    }

    @Test
    fun `een onvolledige controle krijgt nooit het stempel gecontroleerd`() {
        assertThrows(IllegalStateException::class.java) { research(fact,paragraph,"").write() }
        assertFalse(events.any { it.event=="reviewed" })
    }

    @Test
    fun `stream voegt delen samen en weigert afgebroken antwoorden`() {
        val client = StreamingClient(json,"","test")
        val pieces = sequenceOf("""data: {"choices":[{"delta":{"content":"eer"}}]}""",
            """data: {"choices":[{"delta":{"content":"ste\ntweede"},"finish_reason":"stop"}]}""","data: [DONE]")
        val result = mutableListOf<String>()
        client.consume(pieces,result::add)
        assertEquals(listOf("eerste","tweede"),result)
        assertThrows(IllegalStateException::class.java) { client.consume(pieces.take(1),result::add) }
    }
}
