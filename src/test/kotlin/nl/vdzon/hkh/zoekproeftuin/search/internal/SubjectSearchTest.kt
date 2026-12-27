package nl.vdzon.hkh.zoekproeftuin.search.internal

import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence
import nl.vdzon.hkh.zoekproeftuin.graph.model.SubjectIndex
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class SubjectSearchTest {
    private val church = GraphEvidence(1, 10, "St. Lentekerk", 1, "Staat in Zand", "E241", "R027", "zand")
    private val other = church.copy(documentId = 2, nodeId = 20, label = "Lentekerk", claimId = 2)

    @Test fun `volledige naam krijgt voorrang op een afbeelding bij gelijke woordscore`() {
        val image = church.copy(label = "Foto Lentekerk", nodeType = "E144")
        val results = rankGraph(listOf(image, other), words("Geschiedenis van de Lentekerk"))
        assertEquals(2L, results.first().documentId)
        assertEquals(2.25, results.first().score)
    }

    @Test fun `een zeldzame naam wint en herhaalde vermeldingen veranderen de score niet`() {
        val rare = other.copy(documentId = 3, nodeId = 30, label = "Duinkapel")
        val rows = listOf(church, other, rare, rare)
        val hits = rankGraph(rows, listOf("lentekerk", "duinkapel"))
        assertEquals(3L, hits.first().documentId)
        assertEquals(2.0 + kotlin.math.ln(1.5), hits.first().score, 1e-8)
        assertEquals(hits.first().score, rankGraph(rows.distinct(), listOf("lentekerk", "duinkapel")).first().score)
    }

    @Test fun `plaats geeft slechts een voorstel, ook bij identieke naam`() {
        val people = listOf(church, other).map { it.copy(nodeType = "E358", label = "Noor") }
        val index = SubjectIndex(listOf(church, other))
        assertEquals(listOf(other), index.candidates(10))
        assertTrue(SubjectIndex(people).candidates(10).isEmpty())
        assertTrue(SubjectIndex(listOf(church, other.copy(disputed = true))).candidates(10).isEmpty())
        assertTrue(SubjectIndex(listOf(church, other, other.copy(place = "zee"))).candidates(10).isEmpty())
        val hit = rankGraph(listOf(church, other), listOf("lentekerk")).first()
        assertTrue(hit.relatedDocumentIds.isEmpty())
        assertEquals(listOf(2L), hit.candidateDocumentIds)
    }

    @Test fun `een bouwclaim met één deelnemer wint van een locatie en een afbeelding`() {
        val building = other.copy(claimType = "G042", description = "In 1903 voltooid")
        val street = church.copy(nodeType = "E553", claimType = "G042", description = "Gebouwd aan Lentekerk")
        val photo = church.copy(documentId = 3, nodeId = 30, claimId = 3, label = "Foto Lentekerk", nodeType = "E144")
        val hits = rankGraph(listOf(street, building, photo), words("Wanneer is de Lentekerk gebouwd?"))
        assertEquals(2L, hits.first().documentId)
        assertEquals(5.0, hits.first().score)
        // Alleen de straat noemt letterlijk "gebouwd". De bouwclaim blijft bovenaan.
        assertEquals(3.0 + kotlin.math.ln(2.0), hits[1].score, 1e-8)
    }

    @Test fun `drie deelnemers blijven bij één gebeurtenis zonder doorloop naar andere claims`() {
        val rows = listOf(church, church.copy(nodeId = 11), church.copy(nodeId = 12))
        val index = SubjectIndex(rows + rows + other.copy(nodeId = 11))
        assertEquals(rows, index.neighborhood(setOf(10L)))
        assertTrue(index.neighborhood(setOf(0L)).isEmpty())
    }
}
