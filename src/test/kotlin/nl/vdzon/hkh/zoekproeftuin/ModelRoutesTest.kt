package nl.vdzon.hkh.zoekproeftuin

import java.nio.file.Path
import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.codex.model.CodexAnswer
import nl.vdzon.hkh.zoekproeftuin.ontology.model.ArchiveType
import nl.vdzon.hkh.zoekproeftuin.ontology.model.TypeKind
import nl.vdzon.hkh.zoekproeftuin.codex.internal.CodexCli
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.SingleSourcePreview
import nl.vdzon.hkh.zoekproeftuin.extraction.model.*
import nl.vdzon.hkh.zoekproeftuin.openai.OpenAi
import nl.vdzon.hkh.zoekproeftuin.openai.internal.OpenAiClient
import nl.vdzon.hkh.zoekproeftuin.openrouter.OpenRouter
import nl.vdzon.hkh.zoekproeftuin.openrouter.internal.OpenRouterClient
import nl.vdzon.hkh.zoekproeftuin.source.PublicSources
import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import org.mockito.Mockito.*
import tools.jackson.module.kotlin.jacksonObjectMapper

class ModelRoutesTest {
    private val json = jacksonObjectMapper()

    @Test
    fun `OpenRouter zet vectoren in invoervolgorde en weigert een dubbele positie`() {
        val client = OpenRouterClient(json, "")
        val reply = """{"data":[{"index":1,"embedding":[0.5]},{"index":0,"embedding":[1]}]}"""
        assertEquals(listOf(listOf(1.0), listOf(0.5)), client.decodeVectors(reply, 2).vectors)
        assertThrows(IllegalStateException::class.java) { client.decodeVectors(reply.replace(":1,", ":0,"), 2) }
        assertThrows(IllegalStateException::class.java) { client.decodeVectors(reply, 3) }
    }

    @Test
    fun `CLI vereist abonnement en voltooid antwoord`(@TempDir dir: Path) {
        val script = dir.resolve("cli").toFile()
        val cli = CodexCli(json, script.absolutePath)
        fun simulate(login: String, reply: String) {
            script.writeText("""
                #!/bin/sh
                if [ "$1" = login ]; then echo '$login'; exit 0; fi
                grep -q 'openbare tekst' || exit 1
                echo '{"type":"item.completed","item":{"type":"agent_message","text":"ok"}}'
                echo '$reply'
            """.trimIndent())
            script.setExecutable(true)
        }
        val done = """{"type":"turn.completed","usage":{"input_tokens":10,"output_tokens":2}}"""
        simulate("API key", done)
        assertNull(cli.complete("demo", "instructie", "openbare tekst"))
        simulate("Logged in using ChatGPT", """{"type":"turn.failed"}""")
        assertNull(cli.complete("demo", "instructie", "openbare tekst"))
        simulate("Logged in using ChatGPT", done)
        val answer = requireNotNull(cli.complete("demo", "instructie", "openbare tekst"))
        assertEquals(10L, answer.inputTokens)
        assertEquals("ok", answer.text)
    }

    @Test
    fun `beide API routes weigeren afgekapt resultaat en lezen verbruik`() {
        val body = """{"choices":[{"finish_reason":"stop","message":{"content":"{}"}}],
            "usage":{"prompt_tokens":15,"completion_tokens":3}}"""
        val direct = OpenAiClient(json, "")
        val via = OpenRouterClient(json, "")
        assertEquals(15L, direct.decode(body).inputTokens)
        assertEquals(3L, via.decode(body).outputTokens)
        assertNull(via.decode(body).costUsd)
        val priced = body.replace("15,", "15,\"cost\":0.000123,")
        assertEquals(java.math.BigDecimal("0.000123"), via.decode(priced).costUsd)
        assertThrows(IllegalStateException::class.java) { direct.decode(body.replace("stop","length")) }
        assertThrows(IllegalStateException::class.java) { via.decode(body.replace("stop","length")) }
    }

    @Test
    fun `een modelvoorstel bewaart zowel het letterlijke bewijs als de typecode`() {
        val sources = mock(PublicSources::class.java)
        val ontology = mock(Ontology::class.java)
        val person = ArchiveType("E123", TypeKind.E, "Persoon", emptyList(), null, null, emptyList(), 15, 1)
        `when`(ontology.entityTypes()).thenReturn(listOf(person))
        val text = "Noor kent Ada."
        `when`(sources.findPublicText("demo", false)).thenReturn(PublicSource("demo", text))
        val codex = object : Codex {
            override fun complete(model: String, instructions: String, text: String): CodexAnswer {
                assertTrue(instructions.contains("E123 Persoon"))
                return CodexAnswer("""{"facts":[{"subject":"Noor","relation":"kent","objectValue":"Ada",
                    "year":null,"certainty":"certain","evidence":"Noor kent Ada.",
                    "subjectType":"E123","predicateType":null,"objectType":"E123"}]}""", 100, 30)
            }
        }
        val preview = SingleSourcePreview(sources, codex, mock(OpenAi::class.java),
            mock(OpenRouter::class.java), json, ontology)
        val claim = preview.analyze(PreviewQuery("demo", "test", Route.CODEX))!!.claims.single()
        assertEquals("QUOTED", claim.status)
        assertEquals("E123", claim.subjectType)
        assertEquals(text, claim.evidence)
        assertNull(claim.predicateType)
    }

    @Test
    fun `pauze leidt nooit tot een andere aanbieder`() {
        val sources = mock(PublicSources::class.java)
        val codex = mock(Codex::class.java)
        val api = mock(OpenAi::class.java)
        val router = mock(OpenRouter::class.java)
        val preview = SingleSourcePreview(sources, codex, api, router, json, mock(Ontology::class.java))
        `when`(sources.findPublicText("demo", false)).thenReturn(PublicSource("demo", "Openbaar"))
        assertNull(preview.analyze(PreviewQuery("demo", "test", Route.CODEX)))
        verify(codex).complete(eq("test") ?: "", anyString(), eq("Openbaar") ?: "")
        verifyNoInteractions(api, router)
    }
}
