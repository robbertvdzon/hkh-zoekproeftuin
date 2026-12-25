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
    ASTRA("gpt-6.3-astra",8,40,12000),
    TERRA_BATCH("gpt-6.1-terra",1,5,16000),
    FABLE("claude-fable-5-2",8,40,32000);

    fun cost(inTokens: Int, outTokens: Int) = input * inTokens + output * outTokens
    fun reserve(body: String) = cost(body.toByteArray().size + 512, limit)

    fun request(data: Any, json: ObjectMapper, instructions: String = "", flatList: Boolean = false): String {
        val folder = if (flatList) "prompts/flat" else "prompts"
        val prompt = javaClass.getResource("/$folder/${name.lowercase()}.txt")!!.readText() + instructions
        if (this == FABLE) return json.writeValueAsString(mapOf(
            "model" to code, "max_tokens" to limit, "system" to prompt,
            "output_config" to mapOf("effort" to "low"),
            "messages" to listOf(mapOf("role" to "user", "content" to json.writeValueAsString(data)))
        ))
        val messages = listOf(mapOf("role" to "system","content" to prompt),
            mapOf("role" to "user","content" to json.writeValueAsString(data)))
        return json.writeValueAsString(mapOf(
            "model" to code, "messages" to messages, "store" to false,
            "reasoning_effort" to if (this==TERRA || this==TERRA_BATCH) "none" else "low",
            "response_format" to mapOf("type" to "json_object"), "max_completion_tokens" to limit
        ))
    }
}

internal interface ModelClient {
    fun ready(batchReview: Boolean): Boolean
    fun send(model: Model, body: String): String
}

@Component
internal class ProviderClient : ModelClient {
    private val http = HttpClient.newHttpClient()
    private val key = System.getenv("OPENAI_API_KEY")
    private val anthropic = System.getenv("PNF_ANTHROPIC_API_KEY")

    override fun ready(batchReview: Boolean) =
        !key.isNullOrBlank() && (!batchReview || !anthropic.isNullOrBlank())

    override fun send(model: Model, body: String): String {
        val provider = if (model == Model.FABLE) {
            HttpRequest.newBuilder(URI.create("https://api.anthropic.com/v1/messages"))
                .header("x-api-key", requireNotNull(anthropic))
                .header("anthropic-version", "2023-06-01")
        } else {
            HttpRequest.newBuilder(URI.create("https://api.openai.com/v1/chat/completions"))
                .header("Authorization","Bearer $key")
        }
        val request = provider.header("Content-Type","application/json")
            .timeout(Duration.ofMinutes(9))
            .POST(HttpRequest.BodyPublishers.ofString(body)).build()
        val result = http.send(request,HttpResponse.BodyHandlers.ofString())
        if (result.statusCode()!=200) throw ProviderFailure(result.statusCode())
        return result.body()
    }
}

internal class ProviderFailure(val status: Int) : RuntimeException()
