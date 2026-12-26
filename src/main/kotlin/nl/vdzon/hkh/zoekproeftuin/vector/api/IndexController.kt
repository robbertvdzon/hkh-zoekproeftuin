package nl.vdzon.hkh.zoekproeftuin.vector.api

import nl.vdzon.hkh.zoekproeftuin.vector.VectorIndex
import org.springframework.context.annotation.Profile
import org.springframework.web.bind.annotation.*

@RestController
@Profile("trial")
@RequestMapping("/api/trial/vector")
internal class IndexController(private val index: VectorIndex) {
    @GetMapping fun status() = index.status()
    @PostMapping(headers=["X-HKH=local"]) fun build() = index.build()
}
