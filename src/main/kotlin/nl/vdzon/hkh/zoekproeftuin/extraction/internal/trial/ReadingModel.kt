package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import nl.vdzon.hkh.zoekproeftuin.openai.OpenAi
import nl.vdzon.hkh.zoekproeftuin.codex.model.CodexAnswer

@Service
@Profile("trial")
internal class ReadingModel(private val api: OpenAi, private val codex: Codex) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun name(method: String) = when (method) {
        "Codex" -> "gpt-6.1-terra"
        "OpenAI" -> "gpt-4.1-mini"
        else -> throw IllegalArgumentException("Onbekende modelroute")
    }

    /** Hoogstens één betaalde poging voor dit document. Nooit stilzwijgend wisselen. */
    fun request(method: String, model: String, prompt: String, input: String): CodexAnswer? {
        if (method == "Codex") return codex.complete(model, prompt, input)
        require((prompt + input).toByteArray().size <= 100_000) { "Te groot voor de API-proef" }
        return try {
            val result = api.complete(model, prompt, input, 8192)
            CodexAnswer(result.text, result.inputTokens, result.outputTokens)
        } catch (e: Exception) {
            log.warn("stap=api_lezen fout={}", e.javaClass.simpleName)
            null
        }
    }

}
