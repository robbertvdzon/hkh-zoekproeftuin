package nl.vdzon.hkh.zoekserver

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication(scanBasePackages = ["nl.vdzon.hkh.zoekproeftuin"])
class Zoekserver

fun main(args: Array<String>) {
    runApplication<Zoekserver>(*args)
}
