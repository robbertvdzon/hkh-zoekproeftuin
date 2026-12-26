package nl.vdzon.hkh.zoekproeftuin.vector.internal

import java.net.URI
import java.net.http.*
import java.time.Duration
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

/** Geen externe terugvalroute. Ook een lang fragment mag nooit stil worden ingekort. */
@Component
internal class LocalEncoder(private val json: ObjectMapper) {
    val model = "bge-m3:latest"
    private val http = HttpClient.newHttpClient()

    fun encode(texts: List<String>): List<List<Double>> {
        val payload = mapOf("model" to model, "input" to texts, "truncate" to false)
        val request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:11434/api/embed"))
            .timeout(Duration.ofSeconds(60))
            .header("Content-Type","application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        check(response.statusCode() == 200)
        val vectors = json.readTree(response.body()).path("embeddings").toList().map { row -> row.toList().map { it.asDouble() } }
        check(vectors.size == texts.size && vectors.all { it.size == 1024 && it.all(Double::isFinite) })
        return vectors
    }
}
