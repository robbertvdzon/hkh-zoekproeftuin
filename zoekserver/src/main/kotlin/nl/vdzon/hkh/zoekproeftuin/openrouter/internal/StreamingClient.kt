package nl.vdzon.hkh.zoekproeftuin.openrouter.internal

import nl.vdzon.hkh.zoekproeftuin.openrouter.RouterStream
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.TimeUnit

@Component
internal class StreamingClient(
    private val json: ObjectMapper,
    @Value("\${OPENROUTER_TOKEN:}") private val key: String,
    @Value("\${HKH_ARTICLE_MODEL:google/gemini-2.5-flash-lite}") private val model: String,
    @Value("\${HKH_EDITOR_MODEL:openai/gpt-6-luna}") private val editor: String = model
) : RouterStream {
    private val client = HttpClient.newHttpClient()
    private val log = LoggerFactory.getLogger(javaClass)

    override fun lines(instructions: String, input: String, maxTokens: Int, receive: (String) -> Unit) =
        stream(model,instructions,input,maxTokens,receive)

    override fun edit(instructions: String, input: String, maxTokens: Int, receive: (String) -> Unit) =
        stream(editor,instructions,input,maxTokens,receive)

    override fun fragments(instructions: String, input: String, maxTokens: Int, editorial: Boolean,
                           receive: (String) -> Unit) =
        stream(if (editorial) editor else model, instructions, input, maxTokens, receive, fragments = true)

    private fun stream(model: String, instructions: String, input: String, maxTokens: Int,
                       receive: (String) -> Unit, fragments: Boolean = false): java.math.BigDecimal? {
        check(key.isNotBlank())
        val messages = listOf(mapOf("role" to "system", "content" to instructions),
            mapOf("role" to "user", "content" to input))
        val body = mapOf("model" to model, "messages" to messages, "max_tokens" to maxTokens,
            "stream" to true, "temperature" to 0.1, "store" to false)
        val request = HttpRequest.newBuilder(URI.create("https://openrouter.ai/api/v1/chat/completions"))
            .header("Authorization","Bearer $key").header("Content-Type","application/json")
            .timeout(Duration.ofSeconds(60))
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
        response.body().use { stream ->
            check(response.statusCode() == 200) { "OpenRouter HTTP ${response.statusCode()}" }
            val timer = Thread.startVirtualThread { try { TimeUnit.SECONDS.sleep(60); stream.close() } catch (_: InterruptedException) { return@startVirtualThread } }
            try {
                return consume(stream.bufferedReader().lineSequence(), receive, model, fragments)
            } finally {
                timer.interrupt()
            }
        }
    }

    /** SSE-grenzen kunnen midden in een JSON-regel van het model vallen. */
    internal fun consume(events: Sequence<String>, receive: (String) -> Unit, model: String = this.model, fragments: Boolean = false): java.math.BigDecimal? {
        var cost: java.math.BigDecimal? = null
        val pending = StringBuilder()
        var complete = false
        for (line in events) {
            if (!line.startsWith("data:")) continue
            val data = line.substringAfter(':').trim()
            if (data == "[DONE]") break
            val event = json.readTree(data)
            check(!event.has("error"))
            val usage = event.path("usage")
            if (usage.path("cost").isNumber) cost = usage.path("cost").decimalValue()
            if (usage.isObject) log.info("model={} invoer={} uitvoer={} kostenUsd={}", model,
                usage.path("prompt_tokens"),usage.path("completion_tokens"),usage.path("cost"))
            val choice = event.path("choices").path(0)
            val delta = choice.path("delta").path("content")
            if (delta.isString) {
                if (fragments) receive(delta.asString()) else pending.append(delta.asString())
            }
            while ('\n' in pending) {
                val end = pending.indexOf("\n")
                pending.substring(0,end).trim().takeIf { it.isNotEmpty() }?.let(receive)
                pending.delete(0,end+1)
            }
            if (choice.path("finish_reason").asString("") == "stop") complete = true
        }
        check(complete)
        pending.toString().trim().takeIf { it.isNotEmpty() }?.let(receive)
        return cost
    }
}
