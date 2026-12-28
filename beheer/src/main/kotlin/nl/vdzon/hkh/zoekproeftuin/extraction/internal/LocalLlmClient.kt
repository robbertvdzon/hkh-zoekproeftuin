package nl.vdzon.hkh.zoekproeftuin.extraction.internal

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import org.springframework.stereotype.Component
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper

/** Eén lokale aanvraag, zonder externe terugval of automatische herhaling. */
internal interface LlmClient {
    fun extract(prompt: String, description: String): JsonNode
}

@Component
internal class LocalLlmClient(private val json: ObjectMapper) : LlmClient {
    private val http = HttpClient.newHttpClient()
    private val schema = json.readTree(javaClass.getResourceAsStream("/prompts/claims.json")!!)

    override fun extract(prompt: String, description: String): JsonNode {
        val request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:11434/api/generate"))
            .timeout(Duration.ofSeconds(120))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body(prompt, description)))
            .build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        check(response.statusCode() == 200) { "Ollama HTTP ${response.statusCode()}" }
        val result = json.readTree(response.body())
        check(result.path("done_reason").asString() == "stop") { "Onvolledig modelantwoord" }
        return result
    }

    private fun body(prompt: String, description: String) = json.writeValueAsString(mapOf(
        "model" to MODEL, "system" to prompt, "prompt" to description,
        "stream" to false, "think" to false, "format" to schema,
        "options" to mapOf("temperature" to 0, "seed" to 42, "num_predict" to 1024),
    ))

    companion object {
        const val MODEL = "qwen3.5:9b-q4_K_M"
    }
}
