package nl.vdzon.hkh.zoekproeftuin.ontology.internal.collections

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.FieldHit
import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource
import java.time.LocalDate

/** Alleen de vaste velden die de bronmodule voor lokaal gebruik heeft geselecteerd. */
internal class Metadata(source: PublicSource) {
    private val collection = source.collection
    private val fields = (source.fields + source.localFields).filterValues { value ->
        value.any(Char::isLetterOrDigit) && !unknown.matches(value)
    }
    private val hits = mutableSetOf<FieldHit>()

    /** De collectie zegt iets over het record, niet over een specifieke techniek of materiaalsoort. */
    fun collectionType(name: String) {
        hits.add(FieldHit("Collectie", collection, "E", name))
    }

    fun value(field: String) = fields[field]
    fun results() = hits.toList()

    fun entity(field: String, name: String) = add(field, "E", name)
    fun relation(field: String, name: String) = add(field, "R", name)
    fun event(field: String, name: String) = add(field, "G", name)

    private fun add(field: String, kind: String, name: String) {
        val value = fields[field] ?: return
        hits.add(FieldHit(field, value, kind, name))
    }

    /** Een rollenveld kan meerdere namen bevatten. Tel typen, maak geen identiteit op basis van spelling. */
    fun contributor(field: String, role: String) {
        val value = fields[field] ?: return
        if (value.none(Char::isLetter)) return
        relation(field, role)
        identifyParties(field)
    }

    fun identifyParties(field: String) {
        val value = fields[field] ?: return
        for (part in value.split(';')) {
            val name = part.trim()
            when {
                organization.containsMatchIn(name) -> entity(field, "Organisatie")
                personalName.containsMatchIn(name) -> entity(field, "Persoon")
            }
        }
    }

    fun datedEvent(field: String, name: String) {
        val value = fields[field] ?: return
        if (year.matches(value) || runCatching { LocalDate.parse(value, date) }.isSuccess) event(field, name)
    }

    private companion object {
        val unknown = Regex("(?i)^(onbekend|anoniem|geen|n[.]?v[.]?t[.]?|diverse|div[.]|z[.]u[.]?)$")
        val organization = Regex("""(?i)\b(stichting|vereniging|redactie|uitgeverij|gemeente|bestuur|fotostudio|firma|commissie|werkgroep|museum|genootschap|bedrijf|kring|b\.?v|n\.?v)\b""")
        // Voorlopige herkenning van initialen, 'Achternaam, Voornaam' en voornaam + achternaam.
        val personalName = Regex("""^(?:[\p{Lu}][\p{L}’'\-]+(?: [\p{L}’'\-]+)?,\s*\p{Lu}|(?:\p{Lu}\.)+\s*\p{L}|\p{Lu}\p{Ll}+\s+(?:(?:de|den|der|van|ten|ter|te|op|het|in)\s+){0,3}\p{Lu}\p{Ll}+)""")
        val year = Regex("[1-2][0-9]{3}")
        val date = java.time.format.DateTimeFormatter.ofPattern("dd-MM-uuuu")
            .withResolverStyle(java.time.format.ResolverStyle.STRICT)
    }
}

internal fun PublicSource.metadata(rules: Metadata.() -> Unit): List<FieldHit> =
    Metadata(this).apply(rules).results()
