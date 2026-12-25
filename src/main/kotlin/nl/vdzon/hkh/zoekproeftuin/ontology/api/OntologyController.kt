package nl.vdzon.hkh.zoekproeftuin.ontology.api

import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.Inspection
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

internal data class Control(val running: Boolean)

@RestController
@RequestMapping("/api/ontology")
internal class OntologyController(private val service: Ontology, private val view: Inspection) {
    @GetMapping
    fun dashboard() = local(mapOf(
        "progress" to service.progress(), "types" to view.types(), "growth" to view.growth(),
        "decisions" to view.decisions(), "calls" to view.calls()
    ))

    @GetMapping("/calls/{id}")
    fun call(@PathVariable id: Long) = local(view.call(id))

    @GetMapping("/types/{id}")
    fun evidence(@PathVariable id: Long) = local(view.evidence(id))

    @PostMapping("/control", consumes=["application/json"], headers=["X-HKH=local"])
    fun control(@RequestBody control: Control) =
        ResponseEntity.status(if (service.setRunning(control.running)) 200 else 409).body(service.progress())

    private fun local(value: Any) = ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(value)
}
