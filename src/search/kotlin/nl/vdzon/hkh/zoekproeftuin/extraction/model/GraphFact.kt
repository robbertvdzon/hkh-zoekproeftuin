package nl.vdzon.hkh.zoekproeftuin.extraction.model

/** Deelnemers in bronvolgorde, bij een relatie eerst het onderwerp. */
data class GraphFact(
    val claimId: Long, val documentId: Long, val typeId: String,
    val description: String, val participants: List<GraphParticipant>
)
data class GraphParticipant(val entityId: Long, val typeId: String, val name: String, val role: String)

data class ReadingHit(
    val documentId: Long, val claimId: Long?, val description: String, val kind: String,
    val confidence: String, val status: String, val passages: String, val reason: String?, val proofStatus: String, val modality: String?
)
