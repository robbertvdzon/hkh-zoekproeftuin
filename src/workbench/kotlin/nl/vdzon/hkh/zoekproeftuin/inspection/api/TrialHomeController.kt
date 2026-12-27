package nl.vdzon.hkh.zoekproeftuin.inspection.api

import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping

/** De bestaande startpagina blijft beschikbaar voor het oorspronkelijke profiel. */
@Controller
@Profile("trial")
internal class TrialHomeController {
    @GetMapping("/", "/index.html")
    fun home() = "redirect:/proeftuin.html"
}
