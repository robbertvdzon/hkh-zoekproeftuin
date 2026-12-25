package nl.vdzon.hkh.zoekproeftuin.extraction.internal

import nl.vdzon.hkh.zoekproeftuin.extraction.Claim
import nl.vdzon.hkh.zoekproeftuin.source.SourceRecord

internal data class Proposal(
    val subject: String, val relation: String, val objectValue: String,
    val year: Int?, val certainty: String, val evidence: String,
)

/** Alleen een uniek letterlijk fragment in één origineel veld krijgt een vindplaats. */
internal object EvidenceCheck {
    fun assess(record: SourceRecord, fact: Proposal): Claim {
        val hits = positions(record, fact.evidence)
        val location = hits.singleOrNull()
        val warning = when {
            fact.evidence.isBlank() -> "leeg citaat"
            hits.isEmpty() -> "geen letterlijk citaat binnen één veld"
            hits.size > 1 -> "meerdere vindplaatsen"
            fact.subject.isBlank() || fact.relation.isBlank() || fact.objectValue.isBlank() -> "onvolledige bewering"
            fact.year != null && !Regex("(?<![0-9])${fact.year}(?![0-9])").containsMatchIn(fact.evidence) -> "jaar ontbreekt"
            !fact.evidence.contains(fact.subject, ignoreCase = true) -> "onderwerp niet letterlijk in citaat"
            !fact.evidence.contains(fact.objectValue, ignoreCase = true) -> "object niet letterlijk in citaat"
            else -> null
        }
        return Claim(fact.subject, fact.relation, fact.objectValue, fact.year, fact.certainty,
            fact.evidence, location?.first, location?.second, if (warning == null) "QUOTED" else "REVIEW",
            warning ?: "letterlijk teruggevonden, betekenis nog te beoordelen")
    }

    private fun positions(record: SourceRecord, quote: String): List<Pair<Int, Int>> {
        if (quote.isBlank()) return emptyList()
        return buildList {
            for ((column, field) in record.fields) {
                val first = field.indexOf(quote)
                if (first < 0) continue
                add(column to first)
                val second = field.indexOf(quote, first + 1)
                if (second >= 0) add(column to second)
            }
        }
    }
}
