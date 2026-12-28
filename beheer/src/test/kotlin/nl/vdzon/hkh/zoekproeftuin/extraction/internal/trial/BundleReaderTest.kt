package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.codex.model.CodexAnswer
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonObjectMapper

class BundleReaderTest {
    private val json = jacksonObjectMapper()
    private val docs = listOf("Molen", "Winkel").mapIndexed { i, name ->
        TrialDocument(i.toLong(), "beeldbank", "$i", name, mapOf("title" to name))
    }

    @Test fun `onbekende en dubbele ids kunnen geen andere bron overschrijven`() {
        val allowed = setOf(0L, 1L)
        assertTrue(repliesById(json, """[{"id":2}]""", allowed).isEmpty())
        assertEquals(setOf(0L), repliesById(json, """[{"id":1},{"id":0},{"id":1}]""", allowed).keys)
    }

    @Test fun `proef schrijft niets en bij vermenging wordt alleen de goede bron bewaard`() {
        val saved = mutableListOf<Long>()
        val codex = object : Codex {
            override fun complete(model: String, instructions: String, text: String): CodexAnswer {
                assertEquals(2, json.readTree(text).size())
                return CodexAnswer("""[{"id":1},{"id":0}]""", 100, 50)
            }
        }
        val reader = BundleReader(json, codex, { doc, raw ->
            assertEquals(doc.id, json.readTree(raw).path("id").asLong())
            val claim = Assertion("Gaat over", "Molen", mapOf("m" to "onderwerp"), listOf("Molen"))
            val reading = Reading(doc.id, "Molen", "Molen", listOf(NamedEntity("m","Molen","Molen",
                listOf("Molen"))), listOf(claim))
            Evidence(doc.fields).check(reading, emptyMap())
        }, { attempt, _ -> saved.add(attempt.documentId); null })
        assertEquals(listOf(1L), reader.read(docs, "", true).rejected)
        assertTrue(saved.isEmpty())
        reader.read(docs, "", false)
        assertEquals(listOf(0L), saved)
    }
}
