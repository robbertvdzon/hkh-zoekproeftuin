package nl.vdzon.hkh.zoekproeftuin.graph.internal

import nl.vdzon.hkh.zoekproeftuin.extraction.TrialFacts
import nl.vdzon.hkh.zoekproeftuin.graph.TrialGraph
import nl.vdzon.hkh.zoekproeftuin.graph.internal.database.GraphRepository
import nl.vdzon.hkh.zoekproeftuin.graph.model.*
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional

@Service
@Profile("trial")
internal class TrialGraphService(
    private val facts: TrialFacts,
    private val repository: GraphRepository
) : TrialGraph {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun rebuild(): GraphBuild {
        repository.lock()
        val projection = TrialProjection(facts.graphInput())
        repository.refresh(projection.identities())
        return publish(projection)
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    override fun preview(relationsOnly: Boolean): List<GraphEvidence> {
        val input = facts.graphInput()
        val projection = TrialProjection(if (relationsOnly) input.filter { it.typeId.startsWith("R") } else input)
        val identities = projection.identities()
        val assignments = identities.associate { it.entityId to it.entityId } + repository.assignments()
        val labels = repository.evidence().associate { it.nodeId to it.label }
        val nodes = identities.map {
            val node = assignments.getValue(it.entityId)
            GraphEvidence(it.documentId, node, labels[node] ?: it.name, it.claimId, null)
        }
        val byId = nodes.associate { it.nodeId to it.label }
        val links = projection.connections(assignments).flatMap { row ->
            listOf(row.fromNode, row.toNode).map { node ->
                GraphEvidence(row.documentId, node, byId.getValue(node), row.claimId, row.description)
            }
        }
        return (nodes + links).sortedWith(compareBy({ it.documentId }, { it.claimId }, { it.nodeId }))
    }

    @Transactional
    override fun decide(matchId: Long, decision: GraphDecision): GraphBuild? {
        require(decision.decision in setOf("bevestigd", "afgewezen"))
        require(decision.reason.isNotBlank() && decision.reason.length <= 500)
        repository.lock()
        val projection = TrialProjection(facts.graphInput())
        repository.refresh(projection.identities())
        if (!repository.decide(matchId, decision)) {
            publish(projection)
            return null
        }
        return publish(projection)
    }

    private fun publish(projection: TrialProjection): GraphBuild {
        val connections = projection.connections(repository.assignments())
        val result = repository.replaceConnections(connections)
        log.info("stap=graph_opbouwen knopen={} verbindingen={} kandidaten={}",
            result.nodes, result.connections, result.candidates)
        return result
    }

    override fun related(documentId: Long) = repository.related(documentId)

    @Transactional(readOnly = true)
    override fun search(query: GraphQuery): List<GraphNode> {
        require(query.text.length <= 200 && query.offset >= 0 && query.limit in 1..100)
        return repository.search(query).also { log.info("stap=graph_zoeken treffers={}", it.size) }
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    override fun explore(nodeId: Long): GraphView? =
        repository.explore(nodeId).also { log.info("stap=graph_verkennen verbindingen={}", it?.links?.size) }
}
