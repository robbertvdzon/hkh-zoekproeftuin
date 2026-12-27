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

    // Een historische afkorting is alleen een zoekaanwijzing bij een nabije treffer.
    fun matches(text: String, subject: String, term: String): Boolean {
        if (term.isBlank() || !text.contains(term,true)) return false
        if (Topics.mentions(text,subject)) return true
        val club = Regex("""(?i)([a-z]{3,5})[ ’'.-]*\d{2,4}""").matchEntire(subject) ?: return false
        val initials = club.groupValues[1].toList().joinToString("""\.\s*""")
        return Regex("""(?i)(?<!\p{L})$initials\.""").findAll(text).any {
            text.substring(maxOf(0,it.range.first-200),minOf(text.length,it.range.last+201)).contains(term,true)
        }
    }

    fun excerpts(documents: List<TrialDocument>, term: String): List<Map<String,Any>> {
        if (term.isBlank()) return emptyList()
        return documents.mapIndexedNotNull { i,doc ->
            val field = doc.fields.values.filter { it.contains(term,true) }.maxByOrNull { it.length }
                ?: return@mapIndexedNotNull null
            val start = field.indexOf(term,ignoreCase=true)
            mapOf("bron" to i+1, "fragment" to field.substring(maxOf(0,start-200),minOf(field.length,start+term.length+240)))
        }.takeLast(10)
    }

    fun append(existing: List<TrialDocument>, candidates: Sequence<TrialDocument>, subject: String?, terms: List<String> = emptyList()): List<TrialDocument> {
        val result = existing.toMutableList()
        val seen = existing.mapTo(mutableSetOf()) { it.id }
        var remaining = 160000 - existing.sumOf { it.fields.values.sumOf(String::length) }
        for (doc in candidates) {
            if (!seen.add(doc.id)) continue
            val length = doc.fields.values.sumOf(String::length)
            if (length == 0 || length > remaining) continue
            if (!subject.isNullOrBlank() && doc.fields.values.none { field ->
                Topics.mentions(field, subject) || terms.any { matches(field,subject,it) }
            }) continue
            result.add(doc)
            remaining -= length
            if (result.size == existing.size + 6) break
        }
        return result
    }
}
