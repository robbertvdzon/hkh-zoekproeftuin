package nl.vdzon.hkh.zoekproeftuin.vector.internal

/** Knip op woordgrenzen met circa 150 tekens overlap. Bewaar ook het laatste korte fragment. */
internal fun passages(fields: Map<String,String>): List<String> {
    val text = fields.values.joinToString("\n")
    val parts = mutableListOf<String>()
    var start = 0
    while (start < text.length) {
        var end = minOf(text.length, start + 1100)
        if (end < text.length) {
            val space = text.lastIndexOf(' ', end)
            if (space > start + 850) end = space
            if (text[end].isLowSurrogate()) end--
        }
        parts.add(text.substring(start, end))
        if (end == text.length) break
        start = end - 150
        if (text[start].isLowSurrogate()) start--
    }
    return parts
}
