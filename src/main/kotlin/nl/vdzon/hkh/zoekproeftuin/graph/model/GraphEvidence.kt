package nl.vdzon.hkh.zoekproeftuin.graph.model

/** Een actieve lokale koppeling of een verbinding met de bijbehorende bewering. */
data class GraphEvidence(val documentId: Long, val nodeId: Long, val label: String, val claimId: Long, val description: String?)
