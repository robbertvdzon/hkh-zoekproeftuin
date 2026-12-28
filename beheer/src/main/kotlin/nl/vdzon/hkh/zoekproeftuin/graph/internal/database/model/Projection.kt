package nl.vdzon.hkh.zoekproeftuin.graph.internal.database.model

internal data class LocalIdentity(
    val entityId: Long, val documentId: Long, val claimId: Long, val typeId: String, val name: String, val location: String? = null
)

internal data class ConnectionRow(
    val claimId: Long, val documentId: Long, val typeId: String, val description: String,
    val fromNode: Long, val toNode: Long, val directed: Boolean
)
