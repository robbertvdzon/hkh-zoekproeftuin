package nl.vdzon.hkh.zoekproeftuin.search.internal

private val ordinary = "de het een van voor naar met en of aan over die welke wat waar wie hoe op in uit is was werden werd zijn er na te bij als heeft hadden voor eerst meer dan".split(" ").toSet()
private val separators = Regex("(?<=\\p{L})[ ’‘'.-]+(?=\\d)(?!\\d{4})")
private val token = Regex("[\\p{L}\\p{N}]+")

internal fun words(text: String): List<String> {
    val all = token.findAll(text.lowercase().replace(separators, "")).map { it.value }.distinct().toList()
    return all.filterNot(ordinary::contains).ifEmpty { all }
}

/** Toon een oorspronkelijke uitsnede, ook bij een match op een genormaliseerde clubnaam. */
internal fun snippet(fields: Collection<String>, terms: List<String>): String {
    val patterns = terms.map { term ->
        Regex(term.replace(Regex("(?<=\\p{L})(?=\\d)(?!\\d{4})"), "[ ’‘'.-]*"), RegexOption.IGNORE_CASE)
    }
    val field = fields.maxByOrNull { text -> patterns.count { it.containsMatchIn(text) } } ?: return ""
    val first = patterns.mapNotNull { it.find(field)?.range?.first }.minOrNull() ?: 0
    return field.drop(maxOf(first - 75, 0)).take(320)
}
