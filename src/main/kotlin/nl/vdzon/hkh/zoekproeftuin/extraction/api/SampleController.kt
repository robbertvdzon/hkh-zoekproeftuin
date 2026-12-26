package nl.vdzon.hkh.zoekproeftuin.extraction.api

import nl.vdzon.hkh.zoekproeftuin.extraction.api.model.SampleRequest
import nl.vdzon.hkh.zoekproeftuin.extraction.api.model.SourceSample
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.LocalFacts
import nl.vdzon.hkh.zoekproeftuin.source.ZcbsSources
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceVersion
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.ArticleAnalysis
import nl.vdzon.hkh.zoekproeftuin.extraction.model.ArticleReading
import org.springframework.beans.factory.annotation.Value
import org.slf4j.LoggerFactory
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import java.io.IOException

/** Eén handmatige lokale import. De optionele lezing volgt na opslag van de bron. */
@org.springframework.context.annotation.Profile("!trial")
@RestController
@RequestMapping("/api/extraction/sample", headers = ["X-HKH=local"])
internal class SampleController(
    private val sources: ZcbsSources,
    private val facts: LocalFacts,
    private val articles: ArticleAnalysis,
    @Value("\${hkh.article.enabled:false}") private val enabled: Boolean
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @PostMapping(consumes = ["application/json"])
    fun importOne(@RequestBody request: SampleRequest) = inspect(load(request), request.analyze)

    @GetMapping("/{version}")
    fun repeat(@PathVariable version: Long) = inspect(sources.read(version))

    @GetMapping("/articles")
    fun search(@RequestParam(defaultValue = "") q: String) =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(articles.search(q))

    private fun load(request: SampleRequest): SourceVersion? = try {
        sources.importOne(request.collection, request.number)
    } catch (error: IllegalArgumentException) {
        throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Controleer collectie en nummer")
    } catch (error: IllegalStateException) {
        throw ResponseStatusException(HttpStatus.CONFLICT, "Controleer export, versie en OCR")
    } catch (error: IOException) {
        throw ResponseStatusException(HttpStatus.CONFLICT, "Bestand niet leesbaar")
    }

    private fun inspect(source: SourceVersion?, analyze: Boolean = false): ResponseEntity<SourceSample> {
        if (source == null) return ResponseEntity.notFound().build()
        val claims = facts.extract(source)
        log.info("stap=lokale_proef aantal={} nakijken={}", claims.size, claims.count { it.status == "REVIEW" })
        val (status, reading) = readArticle(source, analyze)
        log.info("stap=artikel status={}", status)
        val result = SourceSample(source.id, source.origin, source.line, source.fields.size,
            source.ocr?.length, claims, status, reading)
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result)
    }

    private fun readArticle(source: SourceVersion, analyze: Boolean): Pair<String, ArticleReading?> {
        if (source.collection != "artikelen") return "GEEN_ARTIKEL" to null
        articles.read(source.id)?.let { return "BEWAARD" to it }
        if (source.ocr.isNullOrBlank()) return "WACHT_OP_OCR" to null
        if (!analyze || !enabled) return "NIET_GESTART" to null
        val article = sources.publicArticle(source) ?: return "ALLEEN_LOKAAL" to null
        val reading = articles.analyze(source.id, article) ?: return "ONVOLTOOID" to null
        val status = if (reading.reusedFrom == null) "GELEZEN" else "HERGEBRUIKT"
        return status to reading
    }
}
