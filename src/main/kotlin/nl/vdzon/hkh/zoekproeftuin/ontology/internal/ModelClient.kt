package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

/** Prijzen in microdollars per token. Reserveer conservatief één token per UTF-8-byte plus verpakking. */
internal enum class Model(val code: String, val input: Long, val output: Long, val limit: Int) {
    TERRA("gpt-6.1-terra",1,5,3000),
    ASTRA("gpt-6.3-astra",8,40,12000);

    fun cost(inTokens: Int, outTokens: Int) = input * inTokens + output * outTokens
    fun reserve(body: String) = cost(body.toByteArray().size + 512, limit)

    fun request(data: Any, json: ObjectMapper, instructions: String = "", flatList: Boolean = false): String {
        val folder = if (flatList) "prompts/flat" else "prompts"
        val prompt = javaClass.getResource("/$folder/${name.lowercase()}.txt")!!.readText() + instructions
        val messages = listOf(mapOf("role" to "system","content" to prompt),
            mapOf("role" to "user","content" to json.writeValueAsString(data)))
        return json.writeValueAsString(mapOf(
            "model" to code, "messages" to messages, "store" to false,
            "reasoning_effort" to if (this==TERRA) "none" else "low",
            "response_format" to mapOf("type" to "json_object"), "max_completion_tokens" to limit
        ))
    }
}

internal interface ModelClient {
    fun ready(): Boolean
    fun send(body: String): String
}

@Component
internal class OpenAiClient : ModelClient {
    private val http = HttpClient.newHttpClient()
    private val key = System.getenv("OPENAI_API_KEY")
    override fun ready() = !key.isNullOrBlank()

    override fun send(body: String): String {
        check(ready())
        val request = HttpRequest.newBuilder(URI.create("https://api.openai.com/v1/chat/completions"))
            .header("Content-Type","application/json")
            .header("Authorization","Bearer $key")
            .timeout(Duration.ofMinutes(4))
            .POST(HttpRequest.BodyPublishers.ofString(body)).build()
        val result = http.send(request,HttpResponse.BodyHandlers.ofString())
        if (result.statusCode()!=200) throw ProviderFailure(result.statusCode())
        return result.body()
    }
}

internal class ProviderFailure(val status: Int) : RuntimeException()
