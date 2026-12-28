package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.codex.model.CodexAnswer
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ExtractionRepository
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import tools.jackson.module.kotlin.jacksonObjectMapper

class LongOcrTest {
    private val json = jacksonObjectMapper()
    private val types = mapOf("E358" to "E358")
    private val doc = TrialDocument(42,"archief","1","Club",mapOf("title" to "Club","ocr" to "Jan Jo Jan"))

    @Test
    fun `alle tekst komt mee inclusief overlappende context en hele Unicode tekens`() {
        val text = "📷".repeat(51) + "\n" + "Tekst ".repeat(20)
        val parts = splitOcr(text,17,3)
        assertEquals(0,parts.first().start)
        assertEquals(text.length,parts.last().end)
        for (part in parts) {
            assertFalse(text[part.start].isLowSurrogate())
            assertFalse(text[part.end-1].isHighSurrogate())
            assertTrue(part.end - part.start <= 17)
        }
        assertTrue(parts.zipWithNext().all { (left,right) -> left.start < right.start && left.end - right.start >= 3 })
    }

    @Test
    fun `zelfde bewijs in overlap telt eenmaal terwijl naamgenoten apart blijven`() {
        val merged = LongOcr(doc)
        for ((i,part) in listOf(OcrPart(0,6),OcrPart(4,10)).withIndex()) {
            val people = listOf(NamedEntity("p","E358","Jan",listOf("Jan")),NamedEntity("q$i","E358","Jo",listOf("Jo")))
            val facts = people.map { Assertion("Gaat over",it.name,mapOf(it.key to "persoon"),it.quotes) }
            val reading = Reading(42,"deel $i","tekst $i",people,facts,listOf(Story("Titel","Detail",listOf("Jo"))))
            val text = doc.fields.getValue("ocr").substring(part.start,part.end)
            merged.append(part,Evidence(mapOf("ocr" to text)).check(reading,types))
        }
        val checked = merged.finish(types)
        assertEquals(3,checked.reading.entities.size)
        assertEquals(3,checked.reading.claims.size)
        assertEquals(1,checked.reading.stories.size)
        assertEquals("deel 0\n\ndeel 1",checked.reading.summary)
        assertEquals("tekst 0\n\ntekst 1",checked.reading.compressed)
        assertEquals(4,checked.proof.getValue(listOf("Jo")).passages.single().start)
        assertEquals("ontbreekt",checked.proof.getValue(listOf("Jan")).status)
    }

    @Test
    fun `na onderbreking alleen resterende delen lezen met metadata en volledige oorspronkelijke invoer bewaren`() {
        val long = doc.copy(fields = doc.fields + ("ocr" to "a".repeat(24_000).plus("einde")))
        val db = mock(ExtractionRepository::class.java)
        val sources = mock(TrialSources::class.java)
        `when`(sources.findCurrent(42)).thenReturn(long)
        val inputs = mutableListOf<String>()
        val fake = object : Codex {
            override fun complete(model: String, instructions: String, text: String): CodexAnswer {
                inputs.add(text)
                return CodexAnswer("deel ${inputs.size}",100,20)
            }
        }
        val reader = LongOcrReader(json,db,sources,fake,types) { slice,raw ->
            Evidence(slice.fields).check(Reading(slice.id,raw,raw,emptyList(),emptyList()),types)
        }
        val (partial,incomplete) = reader.read(long,"model","prompt") { inputs.size == 1 }
        assertNull(incomplete)
        assertTrue(partial.issue!!.startsWith("Codex"))
        `when`(db.partial(42,"model",partial.prompt)).thenReturn(partial.raw)
        val (done,result) = reader.read(long,"model","prompt") { false }
        assertEquals(2,inputs.size)
        assertTrue(inputs.all { json.readTree(it)[0].path("fields").path("title").asString() == "Club" })
        assertEquals("deel 1\n\ndeel 2",result!!.reading.summary)
        assertEquals(modelInput(json,long),json.readTree(done.input).path("input").asString())
        assertEquals(2,json.readTree(done.raw!!).size())
        assertNull(done.issue)
    }
}
