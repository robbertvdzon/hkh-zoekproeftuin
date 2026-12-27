package nl.vdzon.hkh.zoekserver

import nl.vdzon.hkh.zoekproeftuin.article.internal.FieldAnswer
import nl.vdzon.hkh.zoekproeftuin.article.internal.GraphQuestions
import nl.vdzon.hkh.zoekproeftuin.article.model.FactField
import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence
import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphPaths
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class GraphPathTest {
    private val marriage = GraphEvidence(1, 21, "Noor", 31, "Mila trouwde met Noor", "E358", "R012",
        fromNode = 22, toNode = 21)
    private val death = GraphEvidence(1, 22, "Mila", 32, "Mila overleed in 1920", "E358", "G164")
    private fun path(vararg rows: GraphEvidence) = GraphPaths(rows.toList()).find("Noor", "G164", true, true)

    @Test fun `partner werkt in beide richtingen en alleen binnen dezelfde bron`() {
        assertEquals(listOf(marriage, death), path(marriage, death))
        assertEquals(2, path(marriage.copy(fromNode = 21, toNode = 22), death).size)
        assertTrue(path(marriage, death.copy(documentId = 2)).isEmpty())
        assertTrue(path(marriage, death.copy(nodeId = 23)).isEmpty())
        assertTrue(path(marriage.copy(fromNode = null, toNode = null), death).isEmpty())
    }

    @Test fun `onzekere en meervoudige paden geven geen enkelvoudig antwoord`() {
        assertTrue(path(marriage, death, marriage.copy(nodeId = 45)).isEmpty())
        assertTrue(path(marriage, death, death.copy(claimId = 45)).isEmpty())
        assertTrue(path(marriage, death.copy(disputed = true)).isEmpty())
    }

    @Test fun `auteurschap volgt de pijl vanaf de publicatie`() {
        val work = marriage.copy(label = "De Brug", nodeType = "E060", claimType = "R016", fromNode = 21, toNode = 22)
        val author = work.copy(nodeId = 22, label = "Mila", nodeType = "E358")
        val graph = GraphPaths(listOf(work, author))
        assertEquals(listOf(work), graph.find("de brug", "R016", false, false))
        assertTrue(graph.find("Mila", "R016", false, false).isEmpty())
    }

    @Test fun `aanhalingstekens binnen titel blijven staan`() {
        assertEquals("Een \"brug\"", GraphQuestions.parse("Wie schreef «Een \"brug\"»?")?.subject)
        assertNull(GraphQuestions.parse("Vertel over de brug"))
        val pair = requireNotNull(GraphQuestions.parse("Waar is Noor overleden en waar werd zij begraven?"))
        assertTrue(pair.includeBurial)
        assertEquals("Noor",pair.subject)
    }

    @Test fun `catalogus weigert ongeldige datum en vermeldt herkomst`() {
        val q = requireNotNull(GraphQuestions.parse("Wanneer overleed de partner van Noor Vos?"))
        assertTrue(q.viaPartner)
        assertEquals(FactField.DEATH, q.field)
        fun source(date: String) = TrialDocument(1,"bidprent","7","Mila",
            mapOf("spouse_first_names" to "Noor", "spouse_surname" to "Vos", "death_date" to date))
        assertNull(FieldAnswer.read(q, source("31-02-1900")))
        val answer = requireNotNull(FieldAnswer.read(q,source("28-02-1900")))
        assertTrue(answer.fromFields)
        assertTrue(answer.text.contains("Mila"))
    }
}
