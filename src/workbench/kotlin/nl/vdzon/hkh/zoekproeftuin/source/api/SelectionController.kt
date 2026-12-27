package nl.vdzon.hkh.zoekproeftuin.source.api

import nl.vdzon.hkh.zoekproeftuin.source.internal.ExportLayout
import nl.vdzon.hkh.zoekproeftuin.source.internal.SelectionFiles
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException

@RestController
@Profile("trial")
@RequestMapping("/api/trial/files")
internal class SelectionController(private val files: SelectionFiles) {
    private fun layout(name: String) = ExportLayout.entries.find { it.collection == name }
        ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)

    @GetMapping
    fun counts() = files.counts()

    @GetMapping("/selected") fun selected() = files.selected()

    @GetMapping("/{name}")
    fun list(@PathVariable name: String, @RequestParam(defaultValue="") q: String,
             @RequestParam(defaultValue="0") offset: Int) = files.list(layout(name),q,offset)

    @GetMapping("/{name}/{number:[0-9]+}")
    fun preview(@PathVariable name: String,@PathVariable number: String) = files.preview(layout(name),number)

    @PostMapping("/{name}/{number:[0-9]+}",headers=["X-HKH=local"])
    fun add(@PathVariable name: String,@PathVariable number: String) = mapOf("added" to files.add(layout(name),number))
}
