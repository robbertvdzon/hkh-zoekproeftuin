package nl.vdzon.hkh.zoekproeftuin.workbench.internal

import nl.vdzon.hkh.zoekproeftuin.inspection.QueryObserver
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component

/** Alleen de huidige synchrone aanvraag. Geen centrale opslag van vragen en archiefteksten. */
@Component
@Profile("trial")
internal class SearchTrace : QueryObserver {
    private val clock = ThreadLocal<Long>()
    private val log = org.slf4j.LoggerFactory.getLogger(javaClass)
    private val active = ThreadLocal<MutableList<Map<String, Any>>>()

    fun capture(action: () -> Unit): List<Map<String, Any>> {
        val steps = mutableListOf<Map<String, Any>>()
        active.set(steps)
        clock.set(System.nanoTime())
        try {
            action()
            return steps
        } finally {
            active.remove()
            clock.remove()
        }
    }

    override fun rows(sql: String, parameters: List<Any>, result: List<*>) {
        if (active.get() == null) return
        val purpose = when {
            "graph.match" in sql -> "Lees bevestigde knopen, verbindingen en beweringen zonder lijn. De weging per woord volgt in Kotlin."
            "strict_word_similarity" in sql -> "Vergelijk lettergroepen. Tel overeenkomsten vanaf 0,48 per bron op."
            "d.xmin::text," in sql -> "Bouw het woordregister opnieuw op uit actuele openbare velden. De uitvoer toont documentnummers."
            "d.xmin" in sql -> "Controleer welke openbare documenten of versies zijn gewijzigd."
            "ts_rank" in sql -> "Tel exacte woorden en weeg per bron met PostgreSQL."
            "r.collection=?" in sql -> "Bepaal de actuele openbare documenten in deze collectie."
            else -> "Lees de openbare velden van dit document."
        }
        step("SQL · ${result.size} rijen", purpose, mapOf("sql" to sql.trim(), "parameters" to parameters), result)
    }

    fun step(name: String, explanation: String, input: Any, output: Any) {
        val steps = active.get() ?: return
        val now = System.nanoTime()
        val ms = (now - clock.get()) / 1_000_000
        clock.set(now)
        log.info("stap={} duurMs={}", name, ms)
        steps.add(mapOf("name" to name, "ms" to ms, "queryId" to org.slf4j.MDC.get("queryId").orEmpty(), "explanation" to explanation, "input" to input, "output" to output))
    }
}
