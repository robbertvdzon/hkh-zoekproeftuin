package nl.vdzon.hkh.zoekproeftuin.graph.internal.database.model

internal data class FactRow(
    val claimId: Long, val documentId: Long, val typeId: String, val description: String, val nodeId: Long
)
