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
        require(insert != row.has("vervang")) { "Onduidelijke plaats voor de wijziging" }
        val index = row.path(if (insert) "na" else "vervang").asInt(0) - 1
        require(index in original.indices) { "Alineanummer ontbreekt in het artikel" }
        val text = row.path("alinea").asString("").trim()
        require(text.length in 1..2000) { "Lege of te lange alinea" }
        val numbers = row.path("feiten").toList().map { it.asInt(0) }.distinct().toMutableList()
        require(numbers.all { it in 1..known }) { "Onbekend feitnummer" }
        require(insert || index !in replacements) { "Dubbele vervanging van dezelfde alinea" }
        require(!insert || original.size + additions.values.sumOf { it.size } < 24) { "Maximum van 24 alinea’s bereikt" }
        if (extra != null) {
            require(facts.size < 96) { "Maximum van 96 feiten bereikt" }
            facts.add(extra)
            numbers.add(facts.size)
        }
        require(numbers.isNotEmpty()) { "Onderbouwing ontbreekt" }
        if (insert) additions.getOrPut(index) { mutableListOf() }.add(Paragraph(text, numbers))
        else {
            replacements[index] = original[index].copy(text = text, facts = numbers)
        }
    }

    // Nummering in het concept, inclusief ingevoegde alinea’s.
    fun originalsByPosition(): Map<Int, Paragraph> = buildMap {
        var position = 1
        original.forEachIndexed { index, paragraph ->
            put(position, paragraph)
            position += 1 + additions[index].orEmpty().size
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
