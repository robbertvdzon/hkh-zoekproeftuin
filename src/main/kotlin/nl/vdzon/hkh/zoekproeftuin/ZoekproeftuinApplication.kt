package nl.vdzon.hkh.zoekproeftuin

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class ZoekproeftuinApplication

fun main(args: Array<String>) {
    val app = runApplication<ZoekproeftuinApplication>(*args)
    if (app.environment.matchesProfiles("import", "local-trial")) app.close()
}
