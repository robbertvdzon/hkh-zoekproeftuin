package nl.vdzon.hkh.zoekproeftuin.ontology.api

import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.Inspection
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.QueuePreparation
import java.math.BigDecimal
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

internal data class Plan(val budgetUsd: BigDecimal, val size: Int = 100, val interval: Int = 100, val replayIds: List<String>? = null)
internal data class Control(val running: Boolean)

@RestController
@RequestMapping("/api/ontology")
internal class OntologyController(
    private val service: Ontology, private val view: Inspection, private val queue: QueuePreparation
) {
    @PostMapping("/prepare", consumes=["application/json"], headers=["X-HKH=local"])
    fun prepare(@RequestBody plan: Plan): ResponseEntity<*> {
        val budget = try {
            plan.budgetUsd.movePointRight(6).longValueExact()
        } catch (_: ArithmeticException) {
            return ResponseEntity.badRequest().build<Void>()
        }
        if (budget<=0 || plan.size<=0 || plan.interval<=0) return ResponseEntity.badRequest().build<Void>()
        val planned = queue.prepare(plan.size,plan.interval, budget, plan.replayIds)
        return ResponseEntity.status(if (planned) 201 else 409).body(service.progress())
    }

    @GetMapping
    fun dashboard() = local(mapOf(
        "progress" to service.progress(), "types" to view.types(), "growth" to view.growth(),
        "invalid" to view.invalid(), "decisions" to view.decisions(), "calls" to view.calls()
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
