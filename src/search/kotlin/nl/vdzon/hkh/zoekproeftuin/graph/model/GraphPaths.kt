package nl.vdzon.hkh.zoekproeftuin.graph.model


/** Zoek één ondubbelzinnig pad in de actuele graph. Een exacte naam opent het pad.
 * Alleen een knoop-ID verbindt de stappen. Bij naamgenoten of meerdere uitkomsten
 * volgt geen voorstel. De uitvoer bevat de onderliggende beweringen in padvolgorde. */
class GraphPaths(private val rows: List<GraphEvidence>) {
    fun find(subject: String, type: String, person: Boolean, viaPartner: Boolean): List<GraphEvidence> {
        val start = rows.asSequence()
            .filter { !person || it.nodeType == "E358" }
            .filter { it.label.trim().equals(subject, ignoreCase = true) }
            .map { it.nodeId }.distinct().singleOrNull() ?: return emptyList()
        if (!viaPartner) return fact(start, type)
        val marriage = fact(start, "R012").singleOrNull() ?: return emptyList()
        val partner = if (marriage.fromNode == start) marriage.toNode else marriage.fromNode
        if (partner == null || partner == start) return emptyList()
        val event = fact(partner, type).singleOrNull() ?: return emptyList()
        if (event.documentId != marriage.documentId) return emptyList()
        return listOf(marriage, event)
    }

    private fun fact(id: Long, type: String): List<GraphEvidence> {
        if (rows.any { it.nodeId == id && it.disputed }) return emptyList()
        val hits = rows.filter { row ->
            row.nodeId == id && row.claimType == type && row.description != null &&
                when (type) {
                    "R012" -> row.fromNode != null && row.toNode != null
                    "G078", "G164" -> row.nodeType == "E358"
                    else -> row.fromNode == id
                }
        }
        return listOfNotNull(hits.singleOrNull())
    }
}
