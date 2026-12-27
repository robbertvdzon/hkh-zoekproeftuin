package nl.vdzon.hkh.zoekproeftuin.graph.internal.database

import nl.vdzon.hkh.zoekproeftuin.graph.internal.database.model.*
import nl.vdzon.hkh.zoekproeftuin.graph.model.*

internal interface GraphRepository : nl.vdzon.hkh.zoekproeftuin.graph.GraphIndex {
    /** Serialiseer schrijvers tot het einde van de transactie. Lezers zien de vorige complete graph. */
    fun lock()

    /** Activeer alleen de huidige entiteiten, met behoud van eerdere handmatige beoordelingen. */
    fun refresh(identities: List<LocalIdentity>)

    /** Eén bevestigde knoop per actuele entiteit. */
    fun assignments(): Map<Long, Long>

    /** Vervang alle beweringen die geen verbinding tussen twee knopen vormen. */
    fun replaceFacts(rows: List<FactRow>)

    /** Vervang de afgeleide verbindingen en lever totalen over de hele graph. */
    fun replaceConnections(rows: List<ConnectionRow>): GraphBuild

    /** Leg een keuze vast voor een nog open kandidaat. False als de kandidaat niet actueel is. */
    fun decide(matchId: Long, decision: GraphDecision): Boolean

    fun related(documentId: Long): List<RelatedSource>
    fun search(query: GraphQuery): List<GraphNode>
    fun namesakes(nodeId: Long): List<GraphNode>
    fun connections(nodeIds: List<Long>): List<GraphLink>
    fun explore(nodeId: Long): GraphView?
}
