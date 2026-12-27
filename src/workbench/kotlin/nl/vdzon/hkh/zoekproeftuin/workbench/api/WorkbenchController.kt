package nl.vdzon.hkh.zoekproeftuin.workbench.api

import nl.vdzon.hkh.zoekproeftuin.workbench.internal.TraceSearch
import org.springframework.context.annotation.Profile
import org.springframework.web.bind.annotation.*

@RestController
@Profile("trial")
internal class WorkbenchController(private val search: TraceSearch) {
    @PostMapping("/api/trial/trace", headers=["X-HKH=local"], consumes=["text/plain"])
    fun trace(@RequestBody question: String, @RequestParam(defaultValue="false") answer: Boolean) =
        search.run(question.trim(), answer)
}
