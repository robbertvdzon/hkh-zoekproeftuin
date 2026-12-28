package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import tools.jackson.module.kotlin.jacksonObjectMapper
import tools.jackson.module.kotlin.readValue
import java.io.File

/** Proef 67. De veldlezer ziet uitsluitend de openbare invoer, nooit Terra's resultaat. */
class MemorialComparisonTest {
    private data class Fact(val type: String, val person: String, val time: String? = null,
                            val other: String? = null, val value: String? = null)

    private fun extract(fields: Map<String,String>): List<Fact> = buildList {
        fun field(key: String) = fields[key]?.trim()?.takeUnless {
            it.isBlank() || it.lowercase() in setOf("onbekend", "?", "-")
        }
        fun name(prefix: String) = listOfNotNull(field(prefix+"first_names"), field(prefix+"surname"))
            .joinToString(" ").ifBlank { null }
        val person = name("") ?: return@buildList
        fun event(type: String, prefix: String) {
            val date = field(prefix+"_date")
            val place = field(prefix+"_place")
            if (date != null || place != null) add(Fact(type,person,date,place))
        }
        event("geboorte","birth")
        event("overlijden","death")
        field("gender")?.let { add(Fact("geslacht",person,value=it)) }
        field("religion")?.let { add(Fact("religie",person,value=it)) }
        field("resting_place")?.let { add(Fact("rustplaats",person,other=it)) }
        name("spouse_")?.let { add(Fact("partner",person,other=it)) }
    }

    private data class Claim(val type: String, val time: String?, val value: String?, val text: String,
                             val names: List<String>, val notes: Boolean)
    private data class Record(val fields: Map<String,String>, val claims: List<Claim>)

    private val categories = mapOf(
        "G078" to "geboorte", "R009" to "geboorte", "G164" to "overlijden",
        "@geslacht" to "geslacht", "@religie" to "religie", "R023" to "rustplaats",
        "Partner van" to "partner", "R012" to "partner"
    )

    private fun normalize(s: String) = s.trim().lowercase().replace(Regex("\\s+")," ")
    private fun value(s: String?) = s?.let(::normalize)?.let {
        if (it in setOf("rooms-katholiek","rooms katholiek","r.k.")) "rk" else it
    }

    // Strikte vergelijking van ingevulde kernwaarden. Extra details bij Terra zijn toegestaan.
    private fun matches(fact: Fact, claim: Claim): Boolean {
        val names = claim.names.map(::normalize)
        return categories[claim.type] == fact.type && normalize(fact.person) in names &&
            (fact.time == null || fact.time == claim.time) &&
            (fact.other == null || normalize(fact.other) in names) &&
            (fact.value == null || value(fact.value) == value(claim.value))
    }

    @Test fun noInferredMarriageOrInventedDate() {
        val facts = extract(mapOf("surname" to "Voorbeeld","birth_place" to "Dorp",
            "spouse_surname" to "Tweede","resting_place" to "Onbekend","notes" to "Gehuwd in 1920"))
        assertEquals(listOf(Fact("geboorte","Voorbeeld",other="Dorp"),
            Fact("partner","Voorbeeld",other="Tweede")), facts)
        val claim = Claim("R012",null,null,"",listOf("Voorbeeld","Tweede"),false)
        assertTrue(matches(facts.last(),claim))
        assertFalse(matches(facts.last(),claim.copy(names=listOf("Voorbeeld","Ander"))))
        assertFalse(matches(facts.first(),claim))
    }

    @Test
    @EnabledIfEnvironmentVariable(named="HKH_BIDPRENT_INPUT", matches=".+")
    fun compareStoredReadings() {
        val json = jacksonObjectMapper()
        val counts = sortedMapOf<String,Int>()
        fun count(key: String) { counts[key] = (counts[key] ?: 0) + 1 }
        File(System.getenv("HKH_BIDPRENT_INPUT")).forEachLine { line ->
            val record = json.readValue<Record>(line)
            val facts = extract(record.fields)
            val unused = record.claims.toMutableList()
            var all = true
            for (fact in facts) {
                val type = fact.type
                count("code.$type")
                if (fact.time != null) {
                    count("dated.$type")
                    if (record.claims.any { categories[it.type] == type && it.time == fact.time })
                        count("sameDate.$type")
                }
                val same = unused.filter { categories[it.type] == type }
                val match = same.firstOrNull { matches(fact,it) }
                if (match == null) {
                    all = false
                    if (same.isNotEmpty() && same.none { normalize(fact.person) in it.names.map(::normalize) })
                        count("differentSubject")
                    count(if (same.isEmpty()) "missing.$type" else "different.$type")
                } else {
                    count("match.$type")
                    unused.remove(match)
                }
            }
            count("documents")
            if (all) count("all")
            if (all && unused.isEmpty()) count("allWithoutExtraRows")
            if (record.fields.containsKey("notes")) count("withNotes")
            record.fields["age"]?.let { age ->
                count("withAge")
                val literal = Regex("(?<![\\p{L}\\d])" + Regex.escape(normalize(age)) + "(?![\\p{L}\\d])")
                if (record.claims.any { literal.containsMatchIn(normalize(it.text)) }) count("literalAge")
            }
            for (claim in record.claims) {
                count("terra")
                if (claim.notes) {
                    count("notesEvidence")
                    if (claim.type !in categories) count("otherTypesWithNotes")
                }
            }
            unused.forEach { count(if(it.notes) "extraWithNotes" else "extraWithoutNotes") }
        }
        assertTrue(counts.getValue("documents") > 0)
        println("proef67 " + counts)
    }
}
