package nl.vdzon.hkh.zoekproeftuin.article.model

/** Een exact benoemd onderwerp en het gevraagde feit, eventueel via de partner. */
internal data class GraphQuestion(val subject: String, val field: FactField, val viaPartner: Boolean = false,
    val includeBurial: Boolean = false)

internal enum class FactField(val code: String, val column: String, val label: String) {
    BIRTH("G078", "birth_date", "Geboortedatum"),
    DEATH("G164", "death_date", "Overlijdensdatum"),
    DEATH_PLACE("G164", "death_place", "Overlijdensplaats"),
    RESTING_PLACE("R023", "resting_place", "Laatste rustplaats"),
    SPOUSE("R012", "spouse_surname", "Partner"),
    AUTHOR("R016", "author", "Auteur"),
    PUBLISHER("R034", "publisher", "Uitgever"),
    PHOTOGRAPHER("R011", "photographer", "Fotograaf"),
    MAKER("R013", "maker", "Maker");

    val personal get() = this == BIRTH || this == DEATH || this == DEATH_PLACE || this == SPOUSE || this == RESTING_PLACE
}
