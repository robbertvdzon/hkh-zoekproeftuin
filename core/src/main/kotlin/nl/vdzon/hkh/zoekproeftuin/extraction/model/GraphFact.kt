package nl.vdzon.hkh.zoekproeftuin.extraction.model

/** Gecontroleerde deelnemers in bronvolgorde. Alleen bij een volledige lijst zijn de oorspronkelijke rollen als paar bruikbaar. */
data class GraphFact(
    val claimId: Long, val documentId: Long, val typeId: String,
    val description: String, val participants: List<GraphParticipant>,
    val participantsComplete: Boolean = true
)
data class GraphParticipant(val entityId: Long, val typeId: String, val name: String, val role: String)

data class ReadingHit(
    val documentId: Long, val claimId: Long?, val description: String, val kind: String,
    val confidence: String, val status: String, val passages: String, val reason: String?, val proofStatus: String, val modality: String?
)
