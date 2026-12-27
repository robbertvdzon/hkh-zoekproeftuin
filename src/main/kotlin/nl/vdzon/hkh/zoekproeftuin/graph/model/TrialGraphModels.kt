package nl.vdzon.hkh.zoekproeftuin.graph.model

data class RelatedSource(val documentId: Long, val nodeId: Long, val label: String, val confirmed: Boolean)

data class GraphQuery(val text: String = "", val offset: Int = 0, val limit: Int = 25)

data class GraphNode(val id: Long, val typeId: String, val label: String, val example: String? = null, val approximate: Boolean = false) {
    val searchName get() = nl.vdzon.hkh.zoekproeftuin.graph.internal.searchName(typeId, label)
}

data class GraphBuild(val nodes: Int, val connections: Int, val candidates: Int)

/** Eén lokale vermelding met een voorbeeldclaim. Andere claims blijven via de entiteit bereikbaar. */
data class GraphSource(val entityId: Long, val documentId: Long, val claimId: Long, val reason: String)

/** De richting is alleen inhoudelijk bij een gerichte relatie. Bij een gebeurtenis gelden de rollen. */
data class GraphLink(
    val claimId: Long,
    val documentId: Long,
    val typeId: String,
    val description: String,
    val origin: GraphNode,
    val destination: GraphNode,
    val directed: Boolean
)

data class GraphCandidate(
    val id: Long, val entityId: Long, val documentId: Long, val target: GraphNode, val reason: String
)

data class GraphDecision(val decision: String, val reason: String)

/** Gezamenlijke weergave van naamgenoten. De knopen blijven zelfstandig. */
data class GraphGroup(val members: List<GraphNode>, val links: List<GraphLink>,
    val neighborhood: List<GraphEvidence>, val candidates: Map<Long, List<Long>>)

data class GraphView(
    val node: GraphNode,
    val sources: List<GraphSource>,
    val links: List<GraphLink>,
    val candidates: List<GraphCandidate>
)
