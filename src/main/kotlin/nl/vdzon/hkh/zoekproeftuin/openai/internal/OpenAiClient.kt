package nl.vdzon.hkh.zoekproeftuin.openai.internal

import nl.vdzon.hkh.zoekproeftuin.openai.OpenAi
import nl.vdzon.hkh.zoekproeftuin.openai.model.OpenAiAnswer
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
internal class OpenAiClient(
    private val json: ObjectMapper,
    @Value("\${OPENAI_API_KEY:}") private val key: String
) : OpenAi {
    private val http = HttpClient.newHttpClient()

    override fun configured() = key.isNotBlank()

    override fun submit(body: String) = post("chat/completions", body)

    override fun embed(model: String, text: String): List<Double> {
        val body = json.writeValueAsString(mapOf("model" to model, "input" to text))
        val vector = json.readTree(post("embeddings", body)).path("data").path(0).path("embedding")
        check(vector.isArray && vector.size() > 0 && vector.all { it.isNumber })
        return vector.toList().map { it.asDouble() }
    }

    override fun complete(model: String, instructions: String, text: String, limit: Int): OpenAiAnswer {
        require(limit > 0)
        val messages = listOf(
            mapOf("role" to "system", "content" to instructions),
            mapOf("role" to "user", "content" to text)
        )
        val body = json.writeValueAsString(mapOf(
            "model" to model, "messages" to messages, "max_completion_tokens" to limit,
            "response_format" to mapOf("type" to "json_object"), "store" to false
        ))
        return decode(post("chat/completions", body))
    }

    internal fun decode(body: String): OpenAiAnswer {
        val answer = json.readTree(body)
        val choice = answer.path("choices").path(0)
        check(choice.path("finish_reason").asString() == "stop") { "Onvolledig antwoord via OpenAi" }
        val usage = answer.path("usage")
        return OpenAiAnswer(
            choice.path("message").path("content").asString(),
            usage.get("prompt_tokens")?.asLong(), usage.get("completion_tokens")?.asLong()
        )
    }

    private fun post(path: String, body: String): String {
        check(key.isNotBlank()) { "Geen sleutel voor OpenAi" }
        val request = HttpRequest.newBuilder(URI.create("https://api.openai.com/v1/$path"))
            .header("Authorization", "Bearer $key")
            .header("Content-Type", "application/json")
            .timeout(Duration.ofMinutes(9))
            .POST(HttpRequest.BodyPublishers.ofString(body)).build()
        val result = http.send(request, HttpResponse.BodyHandlers.ofString())
        check(result.statusCode() == 200) { "OpenAi HTTP ${result.statusCode()}" }
        return result.body()
    }
}
