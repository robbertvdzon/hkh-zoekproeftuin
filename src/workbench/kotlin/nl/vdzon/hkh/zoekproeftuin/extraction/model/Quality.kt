package nl.vdzon.hkh.zoekproeftuin.extraction.model

/** Tellingen binnen de gekozen lezingen van de aangeleverde documentversies. */
data class QualityCounts(
    val readings: Long, val untyped: Long, val claims: Long, val pending: Long, val incomplete: Long, val entities: Long = 0
)

/** Eén lokale entiteit of bewering. Het bewijs verwijst naar de ongewijzigde bron. */
data class CheckItem(
    val id: Long, val documentId: Long, val text: String, val originalType: String?,
    val proof: String, val confidence: String, val passages: String, val status: String
)

/** De oude tekst voorkomt dat een gebruiker ongemerkt een andere wijziging overschrijft. */
data class Correction(val previous: String, val replacement: String, val reason: String)

/** Alleen de actieve lezing mag een oordeel ontvangen. Een beoordeling verandert geen feit. */
data class Assessment(
    val documentId: Long, val runId: Long, val claimId: Long?, val subject: String,
    val reviewer: String, val verdict: String, val note: String, val input: String? = null
)

data class EntityClaim(
    val id: Long, val documentId: Long, val entityId: Long, val name: String,
    val typeId: String?, val description: String, val status: String, val proof: String
)

data class TypeUsage(val typeId: String, val records: Long, val documents: Long)
data class TypeExample(val id: Long, val documentId: Long, val label: String, val confidence: String)
