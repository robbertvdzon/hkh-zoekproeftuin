package nl.vdzon.hkh.zoekproeftuin.extraction.model

/**
 * Eén brongebonden bewering, geen uitspraak over historische waarheid.
 * FIELD is een gelezen datumveld, QUOTED een modelvoorstel met vindbaar citaat,
 * REVIEW vraagt controle. Het model kan ook met een echt citaat ongelijk hebben.
 * Kolom en tekenpositie zijn nulgebaseerd en ontbreken bij een onduidelijke vindplaats.
 */
data class Claim(
    val subject: String,
    val predicate: String,
    val objectValue: String,
    val year: Int?,
    val certainty: String,
    val evidence: String,
    val fieldIndex: Int?,
    val startOffset: Int?,
    val status: String,
    val reason: String,
    // Alleen in de eenmalige preview. Historische beweringen hebben geen typesleutels.
    val subjectType: String? = null,
    val predicateType: String? = null,
    val objectType: String? = null,
)
