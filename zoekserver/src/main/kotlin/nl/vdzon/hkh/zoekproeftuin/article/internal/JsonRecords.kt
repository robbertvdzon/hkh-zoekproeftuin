package nl.vdzon.hkh.zoekproeftuin.article.internal

import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper

/** Lees ook een meerregelig object of losse objecten binnen een array. Laat onvolledige uitvoer niet door. */
internal class JsonRecords(private val json: ObjectMapper, private val accept: (JsonNode) -> Unit) {
    private val pending = StringBuilder()
    private var depth = 0
    private var quoted = false
    private var escaped = false

    fun append(value: String) {
        for (c in value) {
            if (depth == 0 && c != '{') continue
            if (quoted && (c == '\n' || c == '\r')) {
                pending.append(' ')
                continue
            }
            pending.append(c)
            when {
                escaped -> escaped = false
                quoted && c == '\\' -> escaped = true
                c == '"' -> quoted = !quoted
                quoted -> continue
                c == '{' -> depth++
                c == '}' -> {
                    depth--
                    if (depth == 0) {
                        accept(json.readTree(pending.toString()))
                        pending.clear()
                    }
                }
            }
        }
    }

    fun finish() = check(depth == 0)
}
