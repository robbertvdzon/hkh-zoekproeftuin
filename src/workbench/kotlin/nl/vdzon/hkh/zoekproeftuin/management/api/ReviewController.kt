package nl.vdzon.hkh.zoekproeftuin.management.api

import nl.vdzon.hkh.zoekproeftuin.management.api.model.Review
import nl.vdzon.hkh.zoekproeftuin.management.internal.DocumentReview
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.extraction.QualityControl
import nl.vdzon.hkh.zoekproeftuin.extraction.model.Assessment
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus.*
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException

@RestController
@Profile("trial")
@RequestMapping("/api/management/documents")
internal class ReviewController(
    private val sources: TrialSources, private val quality: QualityControl, private val review: DocumentReview
) {
    @GetMapping
    fun ids(@RequestParam collection: String) = sources.current(collection)

    @PostMapping("/{id}/advice", headers=["X-HKH=local"])
    @ResponseStatus(NO_CONTENT)
    fun advise(@PathVariable id: Long, @RequestParam run: Long) {
        if (!review.review(id, run)) throw ResponseStatusException(CONFLICT)
    }

    @PostMapping("/{id}/review", headers=["X-HKH=local"])
    @ResponseStatus(NO_CONTENT)
    fun save(@PathVariable id: Long, @RequestBody item: Review) {
        if (id !in sources.currentIds() || item.subject !in setOf("summary","compressed","claim") ||
            (item.subject == "claim") != (item.claim != null) || item.note.length > 2000 ||
            item.verdict !in setOf("goed","twijfel","fout")) throw ResponseStatusException(BAD_REQUEST)
        val result = Assessment(id, item.run, item.claim, item.subject, "handmatig", item.verdict, item.note.trim())
        if (!quality.assess(result)) throw ResponseStatusException(CONFLICT)
    }
}
