package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.model.Fact
import nl.vdzon.hkh.zoekproeftuin.article.model.Paragraph
import tools.jackson.databind.JsonNode

/** Wijzigingen verwijzen naar de oude nummering, ook als er al alinea’s zijn toegevoegd. */
internal class ArticleChanges(private val original: List<Paragraph>, previous: List<Fact>) {
    val facts = previous.toMutableList()
    private val known = previous.size
    private val replacements = mutableMapOf<Int, Paragraph>()
    private val additions = mutableMapOf<Int, MutableList<Paragraph>>()
    private var insufficient = false

    fun apply(row: JsonNode, extra: Fact?) {
        if (row.path("onvoldoende").asBoolean(false)) {
            insufficient = true
            return
        }
        val insert = row.has("na")
        require(insert != row.has("vervang"))
        val index = row.path(if (insert) "na" else "vervang").asInt(0) - 1
        require(index in original.indices)
        val text = row.path("alinea").asString("").trim()
        require(text.length in 1..2000)
        val numbers = row.path("feiten").toList().map { it.asInt(0) }.distinct().toMutableList()
        require(numbers.all { it in 1..known })
        if (extra != null) {
            require(facts.size < 96)
            facts.add(extra)
            numbers.add(facts.size)
        }
        require(numbers.isNotEmpty())
        if (insert) additions.getOrPut(index) { mutableListOf() }.add(Paragraph(text, numbers))
        else {
            require(index !in replacements)
            replacements[index] = original[index].copy(text = text, facts = numbers)
        }
    }

    fun result(): List<Paragraph> {
        if (insufficient) return original
        return buildList {
            original.forEachIndexed { index, part ->
                add(replacements[index] ?: part)
                addAll(additions[index].orEmpty())
            }
            require(size <= 24)
        }
    }
}
