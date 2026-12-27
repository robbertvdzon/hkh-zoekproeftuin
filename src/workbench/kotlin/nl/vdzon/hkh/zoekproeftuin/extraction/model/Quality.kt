package nl.vdzon.hkh.zoekproeftuin.extraction.model

/** Tellingen binnen de gekozen lezingen van de aangeleverde documentversies. */
data class QualityCounts(
    val readings: Long, val untyped: Long, val claims: Long, val pending: Long, val incomplete: Long
)

/** Eén lokale entiteit of bewering. Het bewijs verwijst naar de ongewijzigde bron. */
data class CheckItem(
    val id: Long, val documentId: Long, val text: String, val originalType: String?,
    val proof: String, val confidence: String, val passages: String, val status: String
)

/** De oude tekst voorkomt dat een gebruiker ongemerkt een andere wijziging overschrijft. */
data class Correction(val previous: String, val replacement: String, val reason: String)
