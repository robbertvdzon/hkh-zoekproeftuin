package nl.vdzon.hkh.zoekproeftuin

import java.nio.file.Path
import nl.vdzon.hkh.zoekproeftuin.codex.Codex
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
import org.mockito.Mockito.*
import tools.jackson.module.kotlin.jacksonObjectMapper

class ModelRoutesTest {
    private val json = jacksonObjectMapper()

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
        assertThrows(IllegalStateException::class.java) { direct.decode(body.replace("stop","length")) }
        assertThrows(IllegalStateException::class.java) { via.decode(body.replace("stop","length")) }
    }

    @Test
    fun `pauze leidt nooit tot een andere aanbieder`() {
        val sources = mock(PublicSources::class.java)
        val codex = mock(Codex::class.java)
        val api = mock(OpenAi::class.java)
        val router = mock(OpenRouter::class.java)
        val preview = SingleSourcePreview(sources, codex, api, router, json)
        `when`(sources.findPublicText("demo", false)).thenReturn(PublicSource("demo", "Openbaar"))
        assertNull(preview.analyze(PreviewQuery("demo", "test", Route.CODEX)))
        verify(codex).complete(eq("test") ?: "", anyString(), eq("Openbaar") ?: "")
        verifyNoInteractions(api, router)
    }
}
