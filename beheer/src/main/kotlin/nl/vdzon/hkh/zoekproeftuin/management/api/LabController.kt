package nl.vdzon.hkh.zoekproeftuin.management.api

import nl.vdzon.hkh.zoekproeftuin.management.internal.SearchLab
import nl.vdzon.hkh.zoekproeftuin.vector.IndexLab
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus.BAD_REQUEST
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import tools.jackson.databind.ObjectMapper
import java.io.File

@RestController
@Profile("trial")
@RequestMapping("/api/management/lab")
internal class LabController(private val lab: SearchLab, private val vectors: IndexLab, private val json: ObjectMapper) {
    @GetMapping("/stats")
    fun stats(@RequestParam version: String) = lab.stats(version)

    @GetMapping("/cases")
    fun references(@RequestParam(defaultValue="false") cached: Boolean): List<Map<String, Any>> {
        if (cached) {
            val questions = File("prive/p43/questions")
            if (!questions.isFile) return emptyList()
            return questions.readLines().mapNotNull { line ->
                val (_, question, id) = line.split('|')
                val expected = id.toLongOrNull() ?: return@mapNotNull null
                mapOf("question" to question, "ids" to listOf(expected))
            }
        }
        val file = File("prive/p45/cases.json")
        if (!file.isFile) return emptyList()
        return json.readTree(file).toList().filter { it.path("refs").size() > 0 }.map {
            mapOf("question" to it.path("q").asString(), "ids" to it.path("refs").toList().map { id -> id.asLong() })
        }
    }

    @PostMapping("/restore",headers=["X-HKH=local"])
    fun restore() = mapOf("restored" to vectors.restore())

    @PostMapping("/test",headers=["X-HKH=local"],consumes=["text/plain"])
    fun test(@RequestBody text: String, @RequestParam mode: String, @RequestParam version: String,
             @RequestParam seeds: Int) = if (text.length in 1..200 && text.any { it.isLetterOrDigit() } &&
        mode in setOf("graph","vector","combined") && version in setOf("active","preview","relations") && seeds in setOf(0,1,3) &&
        (seeds != 0 || references(true).any { it["question"] == text }))
        lab.test(text,mode,version,seeds) else throw ResponseStatusException(BAD_REQUEST)
}
