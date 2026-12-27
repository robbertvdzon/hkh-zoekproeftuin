package nl.vdzon.hkh.zoekserver

import nl.vdzon.hkh.zoekproeftuin.article.internal.*
import nl.vdzon.hkh.zoekproeftuin.article.model.*
import nl.vdzon.hkh.zoekproeftuin.openrouter.RouterStream
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import tools.jackson.databind.ObjectMapper

class QuestionAnalysisTest {
    private val json = ObjectMapper()
    private val events = mutableListOf<Update>()
    private val price = "0.001".toBigDecimal()
    private val doc = TrialDocument(1, "test", "1", "Zaal", mapOf("ocr" to "De zaal opende in 1911."))

    private fun router(vararg replies: String) = object : RouterStream {
        val lines = replies.iterator()
        override fun lines(instructions: String, input: String, maxTokens: Int, receive: (String) -> Unit) =
            price.also { receive(lines.next()) }
    }

    private fun topic(text: String) = Topics.resolve(text, emptyList(), true)

    @Test
    fun `alleen enkelvoudige datumvragen krijgen voorrang op de modelanalyse`() {
        assertTrue(QuestionAnalysis.directDate(topic("Wanneer is de zaal gebouwd?")))
        assertFalse(QuestionAnalysis.directDate(topic("Wanneer en waarom is de zaal gebouwd?")))
        assertFalse(QuestionAnalysis.directDate(topic("Vertel hoe de zaal is gebouwd")))
        assertFalse(QuestionAnalysis.directDate(topic("Wanneer was de burgemeester in functie?")))
    }

    @Test
    fun `de naam van een architect is een concreet antwoord en een biografie is open`() {
        val analyser = QuestionAnalysis(router("""{"soort":"open"}""", """{"soort":"open"}"""), json)
        assertTrue(analyser.analyse(topic("Wie was de architect van de zaal?")).plan.concrete)
        assertFalse(analyser.analyse(topic("Wie was Jan Voorbeeld?")).plan.concrete)
    }

    @Test
    fun `de analyse mag geen naam uitvinden of een verhaal tot een feit reduceren`() {
        val model = router("""{"soort":"concreet","naam":"Andere zaal"}""")
        val analysis = QuestionAnalysis(model,json).analyse(topic("Vertel over de zaal"))
        assertEquals(QuestionPlan(false),analysis.plan)
        assertEquals(price,analysis.cost)
    }

    @Test
    fun `alleen vraagwoorden sturen de rangschikking en ongeldige JSON houdt zoeken mogelijk`() {
        val model = router("""{"soort":"concreet","naam":"Zaal","relatie":"opende","tijd":"1911"}""","ongeldig")
        val analyser = QuestionAnalysis(model,json)
        val question = topic("Wanneer opende Zaal?")
        assertEquals(QuestionPlan(true,"Zaal","opende"),analyser.analyse(question).plan)
        assertTrue(analyser.analyse(question).plan.concrete)
        assertFalse(QuestionAnalysis.fallback(topic("De Zaal")).concrete)
        assertTrue(QuestionAnalysis.fallback(topic("Vanaf wanneer was de zaal open?")).concrete)
        assertFalse(QuestionAnalysis.fallback(topic("Wanneer en hoe is de zaal gebouwd?")).concrete)
    }

    @Test
    fun `een open vraag krijgt een gecontroleerd artikel zonder korte verificatie`() {
        val model = router(
            """{"bron":1,"feit":"De zaal opende in 1911.","citaat":"De zaal opende in 1911."}""",
            """{"alinea":"De zaal opende in 1911.","feiten":[1]}""",
            """{"nummer":1,"ongewijzigd":true,"reden":"Gedekt."}"""
        )
        val research = Research("Vertel over de zaal", listOf(doc), model, json, events::add, analysisCost = price)
        research.verify(null)
        research.write()
        assertEquals(listOf("fact","writing","paragraph","audit","revision","reviewed"),events.map { it.event })
        assertEquals("0.004".toBigDecimal(),research.cost(java.math.BigDecimal.ZERO).usd)
    }

    @Test
    fun `citaat over een andere zaak bevestigt geen antwoord`() {
        val model = router("""{"bron":1,"uitkomst":"bevestigd","antwoord":"Club Vlam opende in 1911.","citaat":"De zaal opende in 1911."}""")
        Research("Wanneer opende Club Vlam?",listOf(doc),model,json,events::add,
            plan = QuestionPlan(true,"Club Vlam")).verify(null)
        assertEquals(listOf("verified"),events.map { it.event })
    }

    @Test
    fun `alleen de gecontroleerde eerste zinnen mogen het snelle antwoord bijwerken`() {
        for (lead in listOf("De zaal opende in 1911.", "De zaal opende in 1922.")) {
            events.clear()
            val model = router(
                """{"bron":1,"feit":"De zaal opende in 1911.","citaat":"De zaal opende in 1911."}""",
                """{"alinea":"De zaal opende in 1911.","feiten":[1]}""",
                """{"nummer":1,"kern":"$lead","ongewijzigd":true,"reden":"Gedekt."}"""
            )
            Research("Wanneer opende de zaal?",listOf(doc),model,json,events::add).write()
            assertEquals(lead.contains("1911"), events.any { it.event == "conclusion" })
        }
    }

    @Test
    fun `vervolg hergebruikt de gecontroleerde vondst zonder dubbel feit of nieuwe verificatie`() {
        val model = router(
            """{"bron":1,"uitkomst":"bevestigd","antwoord":"De zaal opende in 1911.","citaat":"De zaal opende in 1911."}""",
            """{"bron":1,"feit":"De zaal opende in 1911.","citaat":"De zaal opende in 1911."}""",
            """{"alinea":"De zaal opende in 1911.","feiten":[1]}""",
            """{"nummer":1,"ongewijzigd":true,"reden":"Gedekt."}"""
        )
        val question = "Wanneer opende de zaal?"
        val first = Research(question, listOf(doc), model, json, events::add, plan = QuestionPlan(true))
        first.verify(null)
        assertEquals(listOf("check","verified"),events.map { it.event })
        assertEquals(price, first.cost(java.math.BigDecimal.ZERO).usd)
        val article = Research(question, listOf(doc), model, json, events::add, plan = QuestionPlan(false), expanded = true)
        article.write(first.confirmedFacts())
        assertEquals(1, events.count { it.event == "fact" })
        assertEquals("reviewed",events.last().event)
    }

    @Test
    fun `vervolgsleutel is aan de vraag gebonden en verloopt`(@org.junit.jupiter.api.io.TempDir dir: java.nio.file.Path) {
        val json = tools.jackson.databind.json.JsonMapper.builder().findAndAddModules().build()
        val recent = RecentReadings(nl.vdzon.hkh.zoekproeftuin.article.internal.database.impl.FileSessions(
            json,dir.toString()))
        val reading = nl.vdzon.hkh.zoekproeftuin.article.internal.model.Reading(
            "Zaal", topic("Zaal"), QuestionPlan(true), listOf(1L), emptyList()
        )
        val key = recent.remember(reading)
        assertNull(recent.lookup(key, "Anders"))
        assertEquals(reading, recent.lookup(key, "Zaal"))
        val hour = java.util.concurrent.TimeUnit.HOURS.toMillis(1)
        val earlier = reading.copy(created = System.currentTimeMillis() - 23 * hour)
        val earlierKey = recent.remember(earlier)
        val expired = recent.remember(reading.copy(created = System.currentTimeMillis() - 24 * hour))
        assertNull(recent.lookup(expired, "Zaal"))
        assertEquals(earlier, recent.lookup(earlierKey, "Zaal"))
        assertEquals(reading, recent.lookup(key, "Zaal"))
    }

    @Test
    fun `kern behoudt afwijkende dateringen en introduceert geen nieuw jaar`() {
        val years = listOf("In 1901", "Tussen 1899 en 1901")
        assertTrue(EvidenceRules.sameYears("Vanaf 1899 tot 1901", years))
        assertFalse(EvidenceRules.sameYears("In 1901", years))
        assertFalse(EvidenceRules.sameYears("In 1899, 1900 of 1901", years))
    }
}
