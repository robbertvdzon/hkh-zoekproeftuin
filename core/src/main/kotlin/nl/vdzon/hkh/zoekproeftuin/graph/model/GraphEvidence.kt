package nl.vdzon.hkh.zoekproeftuin.graph.model

/** De oorspronkelijke naam blijft zichtbaar. Een zoeknaam is nooit een identiteitsbewijs. */
data class GraphEvidence(
    val documentId: Long, val nodeId: Long, val label: String, val claimId: Long,
    val description: String?, val nodeType: String? = null,
    val claimType: String? = null, val place: String? = null, val disputed: Boolean = false,
    /** Alleen bij een verbinding. De richting volgt de opgeslagen volgorde van de deelnemers. */
    val fromNode: Long? = null, val toNode: Long? = null
) {
    val searchName get() = nl.vdzon.hkh.zoekproeftuin.graph.internal.searchName(nodeType, label)
}
