package nl.vdzon.hkh.zoekproeftuin.source.internal

import nl.vdzon.hkh.zoekproeftuin.source.model.TextHit
import kotlin.math.ln

/** BM25 op openbare woorden. Het register bewaart alleen frequenties en documentlengten. */
internal class KeywordIndex(documents: Map<Long, String>) {
    private val counts = mutableMapOf<String, MutableMap<Long, Int>>()
    private val lengths = mutableMapOf<Long, Int>()
    private val average: Double

    init {
        for ((id, body) in documents) {
            val frequencies = (tokens(body) + months(body)).groupingBy { it }.eachCount()
            lengths[id] = frequencies.values.sum()
            for ((word, count) in frequencies) counts.getOrPut(word) { mutableMapOf() }[id] = count
        }
        average = if (lengths.isEmpty()) 1.0 else lengths.values.average().coerceAtLeast(1.0)
    }

    fun search(words: List<String>): List<TextHit> {
        val scores = mutableMapOf<Long, Double>()
        val matched = mutableMapOf<Long, MutableList<String>>()
        for (word in words.flatMap { tokens(it) }.distinct().sorted()) {
            val documents = counts[word] ?: continue
            val rarity = ln((lengths.size + 1.0) / (documents.size + 0.5))
            for ((id, count) in documents) {
                val weight = rarity * frequency(count, lengths.getValue(id))
                scores[id] = scores.getOrDefault(id, 0.0) + weight
                matched.getOrPut(id) { mutableListOf() }.add(word)
            }
        }
        return scores.entries.sortedWith(compareByDescending<Map.Entry<Long, Double>> { it.value }.thenBy { it.key })
            .take(50).map { (id, score) -> TextHit(id, score, matched.getValue(id).joinToString(), matched.getValue(id).size) }
    }

    private fun frequency(count: Int, length: Int): Double {
        val relativeLength = length / average
        val normalization = 1 - B + B * relativeLength
        return count * (K1 + 1) / (count + K1 * normalization)
    }

    private fun tokens(text: String) = word.findAll(text.lowercase().replace(separators, "")).map { it.value }

    // Ook een geldige numerieke dag-maand-jaar geeft een treffer op de maandnaam.
    private fun months(text: String) = date.findAll(text).mapNotNull { match ->
        val (day, month, year) = match.destructured
        try {
            val value = java.time.LocalDate.of(year.toInt(), month.toInt(), day.toInt())
            monthNames[value.monthValue - 1]
        } catch (_: java.time.DateTimeException) {
            null
        }
    }

    private companion object {
        val date = Regex("""(?<!\d)(\d{1,2})[-./](\d{1,2})[-./]([12]\d{3})(?!\d)""")
        val monthNames = "januari februari maart april mei juni juli augustus september oktober november december".split(" ")
        const val K1 = 1.2
        const val B = 0.75
        val word = Regex("""[\p{L}\p{N}]+""")
        val separators = Regex("""(?<=\p{L})[ ’‘'.-]+(?=\d)(?!\d{4})""")
    }
}
