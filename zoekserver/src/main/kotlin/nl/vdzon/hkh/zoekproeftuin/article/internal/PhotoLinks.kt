package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.model.Photo
import nl.vdzon.hkh.zoekproeftuin.article.model.Reference
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/** Gebruik alleen de media-URL die de openbare beeldbank zelf voor dit nummer publiceert. */
@Component
internal class PhotoLinks(private val json: ObjectMapper) {
    private val host = "https://hkh.vdzonsoftware.nl"
    private val client = HttpClient.newHttpClient()

    fun find(ref: Reference): Photo? {
        if (ref.collection != "beeldbank" || !ref.record.matches(Regex("[0-9]{1,12}"))) return null
        val request = HttpRequest.newBuilder(URI.create("$host/api/collections/beeldbank/${ref.record}"))
            .timeout(Duration.ofSeconds(4)).GET().build()
        val response = client.send(request,HttpResponse.BodyHandlers.ofString())
        if (response.statusCode()!=200) return null
        val record = json.readTree(response.body())
        if (record.path("ident").asString("") != ref.record || record.path("collection").asString("")!="beeldbank") return null
        val url = record.path("imageUrl").asString("")
        return if (url.startsWith("$host/api/collection-media/")) Photo(ref.number,url) else null
    }
}
