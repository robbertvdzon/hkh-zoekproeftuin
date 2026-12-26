package nl.vdzon.hkh.zoekproeftuin.openrouter.internal

import nl.vdzon.hkh.zoekproeftuin.openrouter.OpenRouter
import nl.vdzon.hkh.zoekproeftuin.openrouter.model.OpenRouterAnswer
import nl.vdzon.hkh.zoekproeftuin.openrouter.model.OpenRouterVectors
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
internal class OpenRouterClient(
    private val json: ObjectMapper,
    @Value("\${OPENROUTER_TOKEN:}") private val key: String
) : OpenRouter {
    private val http = HttpClient.newHttpClient()

    override fun complete(model: String, instructions: String, text: String, limit: Int): OpenRouterAnswer {
        require(limit > 0)
        val messages = listOf(
            mapOf("role" to "system", "content" to instructions),
            mapOf("role" to "user", "content" to text)
        )
        val body = json.writeValueAsString(mapOf(
            "model" to model, "messages" to messages, "max_tokens" to limit,
            "response_format" to mapOf("type" to "json_object"), "store" to false
        ))
        return decode(post("chat/completions", body))
    }

    internal fun decode(body: String): OpenRouterAnswer {
        val answer = json.readTree(body)
        val choice = answer.path("choices").path(0)
        check(choice.path("finish_reason").asString() == "stop") { "Onvolledig antwoord via OpenRouter" }
        val usage = answer.path("usage")
        return OpenRouterAnswer(
            choice.path("message").path("content").asString(),
            usage.get("prompt_tokens")?.asLong(), usage.get("completion_tokens")?.asLong(),
            usage.get("cost")?.takeIf { it.isNumber }?.decimalValue()
        )
    }

    override fun embed(model: String, texts: List<String>): OpenRouterVectors {
        require(texts.isNotEmpty() && texts.none { it.isBlank() })
        val request = mapOf("model" to model, "input" to texts, "encoding_format" to "float")
        val response = post("embeddings", json.writeValueAsString(request))
        return decodeVectors(response, texts.size)
    }

    internal fun decodeVectors(body: String, count: Int): OpenRouterVectors {
        val response = json.readTree(body)
        val rows = response.path("data").toList().sortedBy { it.path("index").asInt(-1) }
        check(rows.size == count && count > 0)
        val vectors = rows.mapIndexed { index, row ->
            check(row.path("index").asInt(-1) == index && row.path("embedding").isArray)
            row.path("embedding").toList().map {
                check(it.isNumber && it.asDouble().isFinite())
                it.asDouble()
            }
        }
        check(vectors.first().isNotEmpty() && vectors.all { it.size == vectors.first().size })
        val usage = response.path("usage")
        return OpenRouterVectors(
            vectors, usage.get("prompt_tokens")?.asLong(),
            usage.get("cost")?.takeIf { it.isNumber }?.decimalValue()
        )
    }

    private fun post(path: String, body: String): String {
        check(key.isNotBlank()) { "Geen sleutel voor OpenRouter" }
        val request = HttpRequest.newBuilder(URI.create("https://openrouter.ai/api/v1/$path"))
            .header("Authorization", "Bearer $key")
            .header("Content-Type", "application/json")
            .timeout(Duration.ofMinutes(9))
            .POST(HttpRequest.BodyPublishers.ofString(body)).build()
        val result = http.send(request, HttpResponse.BodyHandlers.ofString())
        check(result.statusCode() == 200) { "OpenRouter HTTP ${result.statusCode()}" }
        return result.body()
    }
}
