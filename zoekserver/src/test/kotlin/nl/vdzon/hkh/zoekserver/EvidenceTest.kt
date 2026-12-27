package nl.vdzon.hkh.zoekserver

import nl.vdzon.hkh.zoekproeftuin.article.internal.EvidenceRules
import nl.vdzon.hkh.zoekproeftuin.article.internal.Topics
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class EvidenceTest {
    private val street = Topics.resolve("Wie wonen er op de Testlaam?",listOf("Testlaan"),false)
    private val building = Topics.resolve("Wanneer is de Testkerk gebouwd?",emptyList(),false).copy(name="testkerk")

    @Test
    fun `alleen ondubbelzinnige correcties worden toegepast en letterlijk zoeken blijft mogelijk`() {
        assertEquals("Testlaan",street.name)
        assertTrue(street.present)
        val question = "Wie woonden op de Testlaam?"
        val ambiguous = Topics.resolve(question,listOf("Testlaan","Testlaaklaan"),true)
        assertEquals(question,ambiguous.question)
        assertEquals("Testlaam",ambiguous.name)
        val choice = Topics.resolve("Wie woonde op de Testlaan?",listOf("Bestlaan","Vestlaan"),false)
        assertEquals(2,choice.alternatives.size)
        assertEquals("Testlaan",choice.name)
    }

    @Test
    fun `het bewijs voor bewoning noemt een persoon en hoort bij de gevraagde straat`() {
        assertTrue(EvidenceRules.resident(street,"Jan","Jan woonde op de Testlaan.",""))
        assertFalse(EvidenceRules.resident(street,"Jan","Jan woonde op de Bestlaan.",""))
        assertFalse(EvidenceRules.resident(street,"Jan","Jan bezocht de Testlaan.",""))
        val numbered = street.copy(question="Wie woonde op de Testlaan 12?")
        assertFalse(EvidenceRules.resident(numbered,"Jan","Jan woonde op de Testlaan 123.",""))
        assertTrue(EvidenceRules.resident(numbered,"Jan","Jan woonde op de Testlaan 12.",""))
        assertFalse(EvidenceRules.resident(street,"Club","De 'bewoners' zijn Club en school.","Testlaan"))
    }

    @Test
    fun `geen bijgebouwen of andere jubilea als tegenbewijs`() {
        assertFalse(EvidenceRules.relevant(building,null,"De pastorie ging open.","De pastorie ging open in 1911."))
        val history = Topics.resolve("Geschiedenis van de club",emptyList(),false)
        assertFalse(EvidenceRules.relevant(history,"Vijftig in 1950","Zestig in 1960","Zestig in 1960"))
    }

    @Test
    fun `één overeenkomend woord of jaar bevestigt de bewering niet`() {
        assertEquals("gedeeltelijk",EvidenceRules.compare("Jan was lid","Piet was lid","Piet was lid","bevestigd"))
        assertEquals("gedeeltelijk",EvidenceRules.compare("Jan in 1910","Piet in 1910","Piet in 1910","bevestigd"))
        assertEquals("bevestigd",EvidenceRules.compare("Gebouwd in 1910–1911","Gebouwd in 1910-11","Gebouwd in 1910-11","bevestigd"))
    }

    @Test
    fun `naamvarianten passen zonder deelwoorden mee te nemen`() {
        assertTrue(Topics.mentions("VV ’20","vv20"))
        assertTrue(Topics.mentions("De Test Kerk","testkerk"))
        assertFalse(Topics.mentions("Andere Testkerklaan","testkerk"))
    }
}
