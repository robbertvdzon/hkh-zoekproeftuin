package nl.vdzon.hkh.zoekproeftuin.graph.internal

import nl.vdzon.hkh.zoekproeftuin.archive.FactArchive
import nl.vdzon.hkh.zoekproeftuin.archive.model.Edge
import nl.vdzon.hkh.zoekproeftuin.graph.KnowledgeGraph
import nl.vdzon.hkh.zoekproeftuin.graph.model.Neighborhood
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional

@Service
internal class SourceGraph(private val archive: FactArchive) : KnowledgeGraph {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    override fun explore(document: String, focus: String, depth: Int, direction: String): Neighborhood? {
        require(depth in 1..3 && direction in setOf("in","out","both"))
        val nodes = archive.vertices(document)
        if (nodes.none { it.id == focus }) return null
        val available = archive.edges(document)
        val found = traverse(available, focus, depth, direction)
        val included = found.flatMap { listOf(it.origin, it.destination) }.toSet() + focus
        log.info("stap=graph stappen={} kandidaten={} verbindingen={} knopen={}",
            depth, available.size, found.size, included.size)
        return Neighborhood(focus, nodes.filter { it.id in included }, found)
    }

    /** Breedte-eerst. Elke verbinding verschijnt eenmaal, ook bij cycli of parallelle feiten. */
    private fun traverse(edges: List<Edge>, focus: String, depth: Int, direction: String): List<Edge> {
        val visited = mutableSetOf(focus)
        var frontier = setOf(focus)
        val found = linkedSetOf<Edge>()
        repeat(depth) {
            val next = mutableSetOf<String>()
            for (edge in edges) {
                val forward = direction != "in" && edge.origin in frontier
                val backward = direction != "out" && edge.destination in frontier
                if (forward || backward) found.add(edge)
                if (forward && visited.add(edge.destination)) next.add(edge.destination)
                if (backward && visited.add(edge.origin)) next.add(edge.origin)
            }
            frontier = next
        }
        return found.toList()
    }
}
