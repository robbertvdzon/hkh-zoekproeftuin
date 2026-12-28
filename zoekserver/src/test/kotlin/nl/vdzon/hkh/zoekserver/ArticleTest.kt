package nl.vdzon.hkh.zoekserver

import nl.vdzon.hkh.zoekproeftuin.article.internal.Research
import nl.vdzon.hkh.zoekproeftuin.article.internal.imageCaption
import nl.vdzon.hkh.zoekproeftuin.article.internal.parseEdit
import nl.vdzon.hkh.zoekproeftuin.article.internal.readEdit
import nl.vdzon.hkh.zoekproeftuin.article.internal.earlyPhotos
import nl.vdzon.hkh.zoekproeftuin.article.internal.supportsEdit
import nl.vdzon.hkh.zoekproeftuin.article.internal.EditSources
import nl.vdzon.hkh.zoekproeftuin.article.internal.JsonRecords
import nl.vdzon.hkh.zoekproeftuin.article.model.*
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
            override fun lines(instructions: String, input: String, maxTokens: Int, receive: (String) -> Unit): java.math.BigDecimal? {
                replies.next().lines().forEach(receive)
                return null
            }
        }
        return Research("Wanneer ging de zaal open?",listOf(doc),fake,json,events::add)
    }

    @Test
    fun `citaat behoudt de oorspronkelijke context`() {
        val proof = research().proof(json.readTree("""{"bron":1,"citaat":"opende de zaal"}"""))!!
        assertEquals(doc.fields["ocr"],proof.context["ocr"])
    }

    @Test
    fun `beeldonderwerp staat in titel of eerste zin`() {
        assertNull(imageCaption("Sport","Hier lag een veld. Later kwam er een tribune.","tribune"))
        assertEquals("De hoofdtribune",imageCaption("Sport","De hoofdtribune<br>Meer tekst","tribune"))
    }

    private fun accepted(number: Int) = """{"nummer":$number,"ongewijzigd":true,"reden":"Juist"}"""

    @Test
    fun `hervatting behoudt eerdere oordelen en negeert regels buiten de groep`() {
        val parts = (1..6).map { Paragraph("Zin $it", listOf(1)) }
        val state = nl.vdzon.hkh.zoekproeftuin.article.internal.model.PendingAudit(parts, emptyList(), null)
        val first = research(accepted(6) + accepted(1) + "{", (2..5).joinToString("") { accepted(it) }, "", "")
        assertThrows(IllegalStateException::class.java) { first.resume(state) }
        assertEquals(5, first.pending!!.checked.size)
        assertTrue(first.checkedArticle.isEmpty())
        val second = research(accepted(6))
        second.resume(first.pending!!)
        assertEquals(parts, second.checkedArticle)
        assertEquals(6, events.count { it.event == "revision" })
        assertEquals(1, events.count { it.event == "reviewed" })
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
        assertEquals(listOf("fact","writing","paragraph","audit","revision","reviewed"),events.map { it.event })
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

    @Test
    fun `compacte goedkeuring bewaart de volledige tekst en de verwijzingen`() {
        research(fact,paragraph,"""{"nummer":1,"ongewijzigd":true,"reden":"Gedekt door het citaat."}""").write()
        val change = events.single { it.event=="revision" }.data as nl.vdzon.hkh.zoekproeftuin.article.model.Revision
        assertEquals("De zaal ging open.", change.replacement)
        assertEquals(listOf(1), change.facts)
    }

    @Test
    fun `een goedkeuring met tegenstrijdige wijziging wordt geweigerd`() {
        val invalid = """{"nummer":1,"ongewijzigd":true,"tekst":"Toch anders.","reden":"Fout","feiten":[1]}"""
        assertThrows(IllegalStateException::class.java) { research(fact,paragraph,invalid).write() }
        assertFalse(events.any { it.event=="reviewed" })
    }

    @Test
    fun `een middengrote oogst vraagt spreiding voor een lang artikel`() {
        val service = research()
        assertFalse(service.supportsLongArticle(11,10))
        assertFalse(service.supportsLongArticle(18,1))
        assertTrue(service.supportsLongArticle(18,4))
        assertTrue(service.supportsLongArticle(30,2))
    }

    @Test
    fun `alleen de laatste gebruiksopgave van een stream telt`() {
        val client = StreamingClient(json,"","test")
        val response = sequenceOf(
            """data: {"usage":{"cost":0.001},"choices":[{"finish_reason":"stop"}]}""",
            """data: {"usage":{"cost":0.002},"choices":[]}""","data: [DONE]")
        assertEquals("0.002".toBigDecimal(),client.consume(response,{}))
    }

    @Test
    fun `ontbrekende modelprijs maakt de raming onvolledig`() {
        val service = research("{}")
        service.verify(null)
        val cost = service.cost("0.00001".toBigDecimal())
        assertFalse(cost.complete)
        assertEquals("0.00001".toBigDecimal(),cost.usd)
    }

    @Test
    fun `eerste alinea komt voor het regeleinde zonder woorden te splitsen`() {
        val received = mutableListOf<String>()
        val records = JsonRecords(json) { received.add(it.path("alinea").asString()) }
        fun event(text: String) = "data: " + json.writeValueAsString(
            mapOf("choices" to listOf(mapOf("delta" to mapOf("content" to text))))
        )
        val events = sequence {
            yield(event("""[{"alinea":"Ge"""))
            assertTrue(received.isEmpty())
            yield(event("""bouw }"}, """))
            assertEquals(listOf("Gebouw }"), received)
            yield(event("""{"alinea":"Twee"}]"""))
            yield("""data: {"choices":[{"finish_reason":"stop"}]}""")
        }
        StreamingClient(json,"","test").consume(events, records::append, fragments = true)
        records.finish()
        assertEquals(listOf("Gebouw }","Twee"), received)
    }

    @Test
    fun `controle mag de alinea na een invoeging niet herschrijven`() {
        val old = saved + Paragraph("Oude slotzin.", listOf(1))
        val service = research("""{"na":1,"alinea":"Toevoeging.","feiten":[1]}""", """
            {"nummer":3,"alinea":"Ongevraagde correctie.","feiten":[1],"reden":"Stijl."}
            {"nummer":2,"ongewijzigd":true,"reden":"Gedekt."}
        """)
        service.adjust(old, known, "Meer uitleg bij de opening")
        assertEquals(listOf(old.first().text,"Toevoeging.",old.last().text),service.checkedArticle.map { it.text })
        assertEquals(1,events.count { it.event == "revision" })
    }

    @Test
    fun `een ontbrekende komma in het plan verliest de fotowens niet`() {
        val request = "Meer foto's en meer info over de zaal, en een anekdote"
        val plan = parseEdit(request,json.readTree("""{"tekst":"meer info over de zaal en een anekdote","beeld":"zaal"}"""))
        assertEquals("*",plan.image)
        assertEquals(request,plan.text)
        val specific = parseEdit("Meer foto's van de zaal",json.readTree("""{"tekst":"","beeld":"zaal"}"""))
        assertEquals("zaal",specific.image)
    }

    @Test
    fun `ontbrekende kop vereist een inhoudelijk oordeel voordat een alinea wordt gewijzigd`() {
        val service = research("""{"na":1,"alinea":"In 1911.","feiten":[1]}""",
            """{"nummer":2,"tekst":"","reden":"De kop ontbreekt.","feiten":[]}""",accepted(2))
        service.adjust(saved,known,"Meer over de opening")
        assertEquals("In 1911.",service.checkedArticle.last().text)
        assertTrue(events.any { it.event=="retry" })
    }

    @Test
    fun `alleen een aantoonbare toevoeging telt als meer informatie`() {
        val absent = "De beschrijving vermeldt geen datum."
        val extra = "Er waren tien bezoekers."
        val added = listOf(absent,extra,saved.first().text)
        assertFalse(supportsEdit("Meer info",absent,added,saved))
        assertFalse(supportsEdit("Meer info",saved.first().text,added,saved))
        assertFalse(supportsEdit("Meer info","Niet geschreven",added,saved))
        assertTrue(supportsEdit("Meer info",extra,added,saved))
    }

    private val saved = listOf(Paragraph("De zaal ging open.", listOf(1), "Opening"))
    private val known = listOf(Fact("Opening", Passage(1, "ocr", "De club opende de zaal in 1911.")))

    @Test
    fun `uitbreiding bewaart oude alinea en gebruikt alleen de nagekeken toevoeging`() {
        val service = research("""{"na":1,"alinea":"In 1910.","feiten":[],"nieuw":$fact}""", """
            {"nummer":1,"ongewijzigd":true,"reden":"Juist."}
            {"nummer":2,"tekst":"In 1911.","feiten":[2],"reden":"Datum hersteld."}
        """)
        service.adjust(saved, known, "Vertel meer over de opening")
        assertEquals(saved.first(), service.checkedArticle.first())
        assertEquals(Paragraph("In 1911.", listOf(2)), service.checkedArticle.last())
        assertEquals(known.single().proof, service.articleFacts.last().proof)
        assertEquals(1, saved.size)
    }

    @Test
    fun `onjuiste verwijzingen of ontbrekende controle leveren geen nieuwe versie`() {
        for (row in listOf(
            """{"na":1,"alinea":"Test","feiten":[99]}""",
            """{"vervang":2,"alinea":"Test","feiten":[1]}""",
            """{"na":1,"alinea":"Test","nieuw":${fact.replace("1911","1920")}}"""
        )) {
            val service = research(row)
            assertThrows(IllegalArgumentException::class.java) { service.adjust(saved, known, "Meer uitleg") }
            assertTrue(service.checkedArticle.isEmpty())
        }
        val service = research("""{"vervang":1,"alinea":"Nieuwe tekst","feiten":[1]}""","")
        assertThrows(IllegalStateException::class.java) { service.adjust(saved, known, "Korter") }
        assertTrue(service.checkedArticle.isEmpty())
    }

    @Test
    fun `onvoldoende informatie verbruikt geen tweede beoordeling`() {
        val service = research("""{"onvoldoende":true}""")
        service.adjust(saved, known, "Noem alle bezoekers")
        assertTrue(service.checkedArticle.isEmpty())
        assertTrue(events.isEmpty())
    }
    @Test
    fun `verkeerd feitnummer blokkeert geen andere gecontroleerde toevoeging`() {
        val spaced = fact.replace("zaal in", "zaal   in")
        val service = research("""
            {"na":1,"alinea":"Ongeldig","feiten":[999]}
            {"na":1,"alinea":"In 1911.","feiten":[],"nieuw":$spaced}
        """, """
            {"nummer":1,"ongewijzigd":true,"reden":"Juist."}
            {"nummer":2,"ongewijzigd":true,"reden":"Juist."}
        """)
        service.adjust(saved, known, "Meer uitleg")
        assertEquals(2, service.checkedArticle.size)
        assertEquals("In 1911.", service.checkedArticle.last().text)
        assertEquals(known.single().proof, service.articleFacts.last().proof)
        assertEquals("rejected", events.first().event)
    }
    @Test
    fun `extra kerkbronnen volgen na de oude nummers en worden niet afgekapt`() {
        val request = "vertel eens wat meer over personen die aan de kerk gekoppeld zijn"
        val query = EditSources.query("Lentekerk", request)
        assertTrue(query.contains("Lentekerk") && query.contains("personen"))
        val extra = doc.copy(id = 8, fields = mapOf("ocr" to "De pastoor van de Lentekerk."))
        val big = doc.copy(id = 9, fields = mapOf("ocr" to "Lentekerk".repeat(20000)))
        val result = EditSources.append(listOf(doc), sequenceOf(doc, big, doc.copy(id=10), extra, extra), "Lentekerk")
        assertEquals(listOf(doc,extra), result)
    }

    @Test
    fun `afkorting alleen in de buurt van een gezochte naam`() {
        val article = doc.copy(fields=mapOf("ocr" to "L.V.V. won de Stormwedstrijd"))
        assertTrue(EditSources.matches(article.fields.getValue("ocr"),"lvv23","Storm"))
        assertFalse(EditSources.matches("L.V.V. " + "x".repeat(220) + " Storm","lvv23","Storm"))
        assertFalse(EditSources.matches("L.V.V. won de Stormwedstrijd","lvb23","Storm"))
        assertEquals(listOf(article),EditSources.append(emptyList(),sequenceOf(article),"lvv23",listOf("Storm")))
        assertEquals(1,EditSources.excerpts(listOf(article),"storm").single()["bron"])
    }

    @Test
    fun `opmaak en andere formulering behouden alle wensen ook bij onvolledig oordeel`() {
        val plan = readEdit("Meer foto's over het begin en meer over Storm en bestuur",listOf("```json",
            """{"beeld":"*","onderdelen":[{"wens":"uitbreiding over Storm","zoekterm":"Storm"},{"wens":"bestuur","zoekterm":"bestuur"}]}""","```"),json)
        assertTrue(plan.early)
        val explanation = parseEdit("Geef uitleg bij de foto uit de beginjaren",json.readTree("""{"tekst":"uitleg","beeld":""}"""))
        assertTrue(explanation.image.isEmpty())
        assertEquals(listOf("Storm","bestuur"),plan.tasks.map { it.term })
        research("""{"id":2,"fragment":"verzonnen"}""").reportEdit(plan.text,emptyList(),plan.tasks)
        val rows = json.readTree(json.writeValueAsString(events.last().data))
        assertEquals(2,rows.size())
        assertEquals("uitbreiding over Storm",rows[0].path("label").asString())
        assertEquals("Niet aangetoond",rows[1].path("status").asString())
    }

    @Test
    fun `vroege beelden sluiten latere en tegenstrijdige dateringen uit`() {
        fun picture(date: String, text: String) = doc.copy(collection="beeldbank",fields=mapOf("photo_date" to date,"description" to text))
        val first = picture("1923","Lentewind op het veld")
        val photos = earlyPhotos(listOf(picture("1960","Lentewind"),picture("1924","Lentewind in 1933"),first),"Lentewind")
        assertEquals(listOf(1923 to first),photos)
    }

    @Test
    fun `een compacte parafrase wordt nooit een origineel citaat`() {
        val inputs = mutableListOf<String>()
        val fake = object : RouterStream {
            val rows = listOf("""{"bron":1,"feit":"Onjuist","citaat":"Alleen compact"}""",
                fact,paragraph,accepted(1)).iterator()
            override fun lines(instructions: String, input: String, maxTokens: Int, receive: (String) -> Unit): java.math.BigDecimal? {
                inputs.add(input)
                receive(rows.next())
                return null
            }
        }
        val test = Research("Vertel over de zaal", listOf(doc), fake, json, events::add,
            compact = mapOf(doc.id to "Alleen compact"), dynamic = true)
        test.write()
        assertTrue(inputs.first().contains("Alleen compact"))
        assertTrue(inputs.last().contains(doc.fields.getValue("ocr")))
        assertEquals(1, test.checkedArticle.size)
        assertFalse(test.articleFacts.any { it.text == "Onjuist" })
    }

    @Test
    fun `alleen de voornaam volstaat niet voor een biografie`() {
        val question = "Wie was Jan de Wit?"
        fun accepts(text: String) = nl.vdzon.hkh.zoekproeftuin.article.internal.matchesIdentity(
            question,"Jan de Wit",doc.copy(fields = mapOf("ocr" to text)))
        assertFalse(accepts("Jan van Dam opende de zaal."))
        assertTrue(accepts("De Wit, Jan opende de zaal."))
    }
}
