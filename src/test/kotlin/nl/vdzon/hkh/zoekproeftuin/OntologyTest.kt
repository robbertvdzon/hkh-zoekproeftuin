package nl.vdzon.hkh.zoekproeftuin

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.*
import nl.vdzon.hkh.zoekproeftuin.source.internal.publicText
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class OntologyTest {
    @Test
    fun `alleen letterlijk bewijs binnen een openbaar veld telt`() {
        val hit = Hit(22,"kasteel","Het kasteel")
        hit.verify("Het kasteel is oud")
        assertThrows(IllegalArgumentException::class.java) { hit.verify("Een ander kasteel") }
        assertThrows(IllegalArgumentException::class.java) { hit.copy(alias="slot").verify("Het kasteel") }
        assertThrows(IllegalArgumentException::class.java) { hit.copy(quote="Het\nkasteel").verify("Het\nkasteel") }
    }

    @Test
    fun `beheervelden links en records zonder internetnummer verlaten de machine niet`() {
        val row = MutableList(26) { "" }
        row[0]="privé"
        row[6]="Test"
        fun text() = publicText("artikelen",row.joinToString("\t"))
        assertNull(text())
        row[21]="1234"
        assertEquals("Test",text())
        row[6]="www.example.com"
        assertNull(text())
    }

    @Test
    fun `reservering dekt de volledige uitvoer`() {
        assertTrue(Model.ASTRA.reserve("é") >= Model.ASTRA.cost(2,12000))
        assertEquals(600L,Model.TERRA.cost(100,100))
    }
}
