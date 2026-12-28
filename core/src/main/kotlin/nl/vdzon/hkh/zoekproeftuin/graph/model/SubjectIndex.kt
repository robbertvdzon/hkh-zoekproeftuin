package nl.vdzon.hkh.zoekproeftuin.graph.model

/**
 * Eén stap vanuit een knoop naar de beweringen en hun deelnemers in dezelfde bron.
 * Een naamgroep is een zoekingang. Alleen dezelfde knoop-ID betekent dezelfde identiteit.
 * Bij een eenduidige plaatsrelatie geven we voor gebouwen en straten ook vergelijkbare
 * knopen terug, uitsluitend als controlevoorstel. Er is geen transitieve uitbreiding.
 */
class SubjectIndex(rows: List<GraphEvidence>) {
    val nodes = rows.groupBy { it.nodeId }
    private val claims = rows.filter { it.description != null }.groupBy { it.claimId }
    private val located = nodes.values.mapNotNull { group ->
        val node = group.first()
        if (node.nodeType !in setOf("E241", "E237", "E553") || group.any { it.disputed }) return@mapNotNull null
        val places = group.mapNotNull { it.place }.distinct()
        val place = places.singleOrNull() ?: return@mapNotNull null
        Triple(node.nodeType, node.searchName, place) to node
    }.groupBy({ it.first }, { it.second })

    /** Eén regel per deelnemer, ook bij een gebeurtenis met meer dan twee deelnemers. */
    fun neighborhood(ids: Set<Long>): List<GraphEvidence> =
        ids.flatMap { nodes[it].orEmpty() }.map { it.claimId }.distinct()
            .flatMap { claims[it].orEmpty() }.distinctBy { it.claimId to it.nodeId }

    fun candidates(id: Long): List<GraphEvidence> {
        val group = nodes[id] ?: return emptyList()
        val node = group.first()
        val place = group.firstNotNullOfOrNull { it.place } ?: return emptyList()
        val peers = located[Triple(node.nodeType, node.searchName, place)].orEmpty()
        if (peers.none { it.nodeId == id }) return emptyList()
        return peers.filter { it.nodeId != id && it.documentId != node.documentId }
    }
}
