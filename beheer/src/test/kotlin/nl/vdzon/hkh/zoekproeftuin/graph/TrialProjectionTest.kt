package nl.vdzon.hkh.zoekproeftuin.graph

import nl.vdzon.hkh.zoekproeftuin.extraction.model.GraphFact
import nl.vdzon.hkh.zoekproeftuin.extraction.model.GraphParticipant
import nl.vdzon.hkh.zoekproeftuin.graph.internal.TrialProjection
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class TrialProjectionTest {
    private val first = GraphParticipant(1, "E358", "Jan", "ouder")
    private val second = GraphParticipant(2, "E358", "Jan", "kind")
    private val fact = GraphFact(12, 31, "R031", "Jan is de ouder van Jan.", listOf(first, second))
    private val assignment = mapOf(1L to 15L, 2L to 10L)

    @Test
    fun `twee overgebleven deelnemers houden het feit zonder onderlinge verbinding`() {
        val projection = TrialProjection(listOf(fact.copy(participantsComplete = false)))
        assertEquals(2, projection.identities().size)
        val links = projection.connections(assignment)
        assertTrue(links.isEmpty())
        assertEquals(setOf(15L, 10L), projection.standalone(assignment, links).map { it.nodeId }.toSet())
    }

    @Test
    fun `twee naamgenoten houden verschillende knopen en de richting van de relatie`() {
        val projection = TrialProjection(listOf(fact))
        assertEquals(2, projection.identities().size)
        val link = projection.connections(assignment).single()
        assertTrue(link.directed)
        assertEquals(15L, link.fromNode)
        assertEquals(10L, link.toNode)
    }

    @Test
    fun `symmetrische relaties en gebeurtenissen hebben een vaste volgorde zonder pijl`() {
        for (code in listOf("R012", "G103")) {
            val projection = TrialProjection(listOf(fact.copy(typeId = code)))
            val link = projection.connections(assignment).single()
            assertFalse(link.directed)
            assertEquals(10L, link.fromNode)
            assertEquals(15L, link.toNode)
        }
    }

    @Test
    fun `behoud losse deelnemers en verzin geen relaties bij meerdere rollen`() {
        val birth = fact.copy(claimId = 20, typeId = "G078", participants = listOf(first))
        val event = fact.copy(typeId = "G103", participants = listOf(first, second, first.copy(entityId = 3)))
        val projection = TrialProjection(listOf(birth, event))
        assertEquals(3, projection.identities().size)
        assertTrue(projection.connections(assignment + (3L to 21L)).isEmpty())
    }

    @Test
    fun `geen zelfverbinding na identificatie van twee deelnemers`() {
        assertTrue(TrialProjection(listOf(fact)).connections(mapOf(1L to 4L, 2L to 4L)).isEmpty())
    }
}
