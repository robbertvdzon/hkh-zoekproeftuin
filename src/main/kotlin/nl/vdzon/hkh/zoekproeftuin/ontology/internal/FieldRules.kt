package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/** Een type per onderbouwende kolom. Een datum zonder bekende betekenis blijft metadata. */
internal data class FieldHit(val field: String, val value: String, val kind: String, val name: String)

internal object FieldRules {
    private val date = DateTimeFormatter.ofPattern("dd-MM-uuuu").withResolverStyle(ResolverStyle.STRICT)
    private val unknown = Regex("(?i)^(onbekend|anoniem|geen|n[.]?v[.]?t[.]?|diverse|div[.]|z[.]u[.]?)$")

    fun extract(fields: Map<String, String>): List<FieldHit> = buildList {
        for ((field, value) in fields) {
            if (value.none(Char::isLetterOrDigit) || unknown.matches(value)) continue
            fun event(name: String) = add(FieldHit(field, value, "G", name))
            fun relation(name: String) = add(FieldHit(field, value, "R", name))
            fun entity(name: String) = add(FieldHit(field, value, "E", name))

            when (field) {
                "8:Geboren op" -> if (validDate(value)) event("Geboorte")
                "22:Overleden op" -> if (validDate(value)) event("Overlijden")
                "6:Geboren te" -> {
                    entity("Plaats")
                    relation("Geboren in")
                }
                "23:Overleden te" -> {
                    entity("Plaats")
                    relation("Overleden in")
                }
                "7:Auteur(s)" -> relation("Geschreven door")
                "9:Uitgever" -> relation("Uitgegeven door")
                "7:Fotograaf" -> relation("Gefotografeerd door")
                "7:Gemaakt door" -> relation("Gemaakt door")
                "12:Plaats/dorp", "25:Plaats" -> entity("Plaats")
                "14:Straatnaam" -> entity("Straat")
                "3:Transactiesoort" -> when (value) {
                    "(Ver-)koopakte" -> event("Verkoop")
                    "Custing- of termijnbrief (hypotheek)" -> event("Hypotheekvestiging")
                }
            }
        }
    }

    private fun validDate(value: String) = runCatching { LocalDate.parse(value, date) }.isSuccess
}
