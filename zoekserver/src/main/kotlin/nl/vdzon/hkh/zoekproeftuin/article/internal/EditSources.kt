package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument

/** Behoud de oorspronkelijke nummering. Vul per beurt aan met maximaal zes
 * volledige documenten, binnen 160.000 tekens aan openbare bronvelden. */
internal object EditSources {
    fun query(subject: String, request: String): String {
        val focus = request.substringBefore(" Zet elk punt in een aparte nieuwe alinea")
        val terms = when {
            Regex("""(?i)\bpast(?:oor|oren|oors)\b""").containsMatchIn(focus) -> "pastoor pastoren"
            Regex("""(?i)\bpersonen\b""").containsMatchIn(focus) -> "personen " + focus
            else -> focus
        }
        return (subject.take(95) + " " + terms).trim().take(200)
    }

    fun append(existing: List<TrialDocument>, candidates: Sequence<TrialDocument>, subject: String?): List<TrialDocument> {
        val result = existing.toMutableList()
        val seen = existing.mapTo(mutableSetOf()) { it.id }
        var remaining = 160000 - existing.sumOf { it.fields.values.sumOf(String::length) }
        for (doc in candidates) {
            if (!seen.add(doc.id)) continue
            val length = doc.fields.values.sumOf(String::length)
            if (length == 0 || length > remaining) continue
            if (!subject.isNullOrBlank() && doc.fields.values.none { Topics.mentions(it, subject) }) continue
            result.add(doc)
            remaining -= length
            if (result.size == existing.size + 6) break
        }
        return result
    }
}
