package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.model.*
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument

/** Gebruik een ingevuld veld alleen bij één actuele, exact overeenkomende bron.
 * Bewaar de omschrijving als catalogusvermelding, los van de graph en de latere verificatie. */
internal object FieldAnswer {
    private val unclear = Regex("""(?i)onbekend|anoniem|\?|^n[.]?v[.]?t|^[-–]+$""")
    private val date = java.time.format.DateTimeFormatter.ofPattern("dd-MM-uuuu")
        .withResolverStyle(java.time.format.ResolverStyle.STRICT)

    fun read(query: GraphQuestion, doc: TrialDocument): Proposal? {
        val fields = doc.fields
        val field = query.field
        val title = doc.title ?: return null
        val raw = fields[field.column]?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val value = when (field) {
            FactField.SPOUSE -> (fields["spouse_first_names"] ?: return null) + " " + raw
            FactField.BIRTH, FactField.DEATH -> {
                if (runCatching { java.time.LocalDate.parse(raw, date) }.isFailure) return null
                raw
            }
            else -> raw
        }
        if (query.viaPartner && (fields["spouse_first_names"] == null || fields["spouse_surname"] == null)) return null
        val subject = if (query.viaPartner) "$title (partner van ${query.subject})" else title
        val text = "Volgens de catalogus · ${field.label} van $subject · $value"
        if (text.length > 280 || unclear.containsMatchIn(value)) return null
        return Proposal(doc.id, text, fromFields = true)
    }
}
