package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument

/** Verdeel de originele tekst zonder tekens te verliezen. De overlap geeft context
 * aan de eerste zin van het volgende deel. Geef de voorkeur aan een regelgrens. */
internal fun splitOcr(text: String, limit: Int = 24_000, overlap: Int = 600): List<OcrPart> {
    require(limit >= 8 && overlap in 1..limit / 4)
    val parts = mutableListOf<OcrPart>()
    var start = 0
    while (start < text.length) {
        var end = minOf(text.length, start + limit)
        if (end < text.length) {
            val region = (end - 1 downTo end - limit / 4)
            val boundary = region.firstOrNull { text[it] == '\n' }
                ?: region.firstOrNull { text[it].isWhitespace() }
            if (boundary != null) end = boundary + 1
            if (text[end].isLowSurrogate()) end--
        }
        parts.add(OcrPart(start,end))
        if (end == text.length) break
        start = end - overlap
        if (text[start].isLowSurrogate()) start--
    }
    return parts
}

/** Alleen dezelfde entiteit met hetzelfde volledige bewijs op dezelfde vindplaats
 * mag terugkomen onder één sleutel. Twee naamgenoten binnen één deel blijven apart. */
internal class LongOcr(private val document: TrialDocument) {
    private val entities = mutableListOf<NamedEntity>()
    private val claims = linkedSetOf<Assertion>()
    private val stories = linkedSetOf<Story>()
    private val summaries = linkedSetOf<String>()
    private val compressed = linkedSetOf<String>()
    private val known = mutableMapOf<Pair<NamedEntity,Proof>,String>()

    fun append(part: OcrPart, checked: CheckedReading) {
        val reading = checked.reading
        require(reading.id == document.id)
        val keys = mutableMapOf<String,String>()
        val used = mutableSetOf<String>()
        for (entity in reading.entities) {
            val proof = checked.entityProof.getValue(entity.key)
            val signature = entity.copy(key = "") to absolute(proof,part.start)
            val existing = known[signature]?.takeUnless { it in used }
            val key = existing ?: "e${entities.size+1}"
            if (existing == null) entities.add(entity.copy(key = key))
            if (proof.status == "volledig") known[signature] = key
            keys[entity.key] = key
            used.add(key)
        }
        for (claim in reading.claims) {
            claims.add(claim.copy(roles = claim.roles.mapKeys { keys.getValue(it.key) }))
        }
        stories.addAll(reading.stories)
        summaries.add(reading.summary)
        compressed.add(reading.compressed)
    }

    private fun absolute(proof: Proof, offset: Int) = proof.copy(passages = proof.passages.map {
        if (it.column_name == "ocr") it.copy(start = it.start + offset, end = it.end + offset) else it
    })

    /** Laat de uiteindelijke controle alle citaten opnieuw in de volledige bron zoeken.
     * Een tekst die daar dubbel voorkomt, krijgt nooit zomaar de eerste vindplaats. */
    fun finish(types: Map<String,String>): CheckedReading {
        val merged = Reading(document.id,summaries.joinToString("\n\n"),compressed.joinToString("\n\n"),
            entities,claims.toList(),stories.toList())
        return Evidence(document.fields).check(merged,types)
    }
}
