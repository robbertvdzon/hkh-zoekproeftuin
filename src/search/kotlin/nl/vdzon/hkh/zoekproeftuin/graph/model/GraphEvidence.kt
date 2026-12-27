package nl.vdzon.hkh.zoekproeftuin.graph.model

/** De oorspronkelijke naam blijft zichtbaar. Een zoeknaam is nooit een identiteitsbewijs. */
data class GraphEvidence(
    val documentId: Long, val nodeId: Long, val label: String, val claimId: Long,
    val description: String?, val nodeType: String? = null,
    val claimType: String? = null, val place: String? = null, val disputed: Boolean = false
) {
    val searchName get() = nl.vdzon.hkh.zoekproeftuin.graph.internal.searchName(nodeType, label)
}
