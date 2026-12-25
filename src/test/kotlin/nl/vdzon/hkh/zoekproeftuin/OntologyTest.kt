package nl.vdzon.hkh.zoekproeftuin

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Hit
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.*
import nl.vdzon.hkh.zoekproeftuin.source.internal.publicText
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class OntologyTest {
    @Test
    fun `alleen geldige datums met de juiste veldnaam leveren een gebeurtenis`() {
        val hits = FieldRules.extract(mapOf("8:Geboren op" to "29-02-1900",
            "22:Overleden op" to "01-01-1980", "8:Datum" to "02-02-1980", "7:Auteur(s)" to "onbekend"))
        assertEquals(listOf("Overlijden"), hits.map { it.name })
    }

    @Test
    fun `vaste waarden blijven buiten de modeltekst`() {
        val header = (0..9).joinToString("\t") { if (it == 7) "7:Auteur(s)" else "veld$it" }
        val line = "\t\t\t\t\tTitel\tVerhaal\tVoorbeeld\t1900\tUitgever"
        val source = nl.vdzon.hkh.zoekproeftuin.source.internal.splitSource("test", "library", header, line)
        assertEquals("Titel\nVerhaal", source.text)
        assertEquals("Geschreven door", FieldRules.extract(source.fields).single().name)
    }

    @Test
    fun `wachtrij trekt om en om en slaat lege collecties over`() {
        val groups = mapOf("a" to listOf("a1","a2"), "b" to listOf("b1"), "c" to emptyList())
        val ids = interleave(groups,5)
        assertEquals(3,ids.distinct().size)
        assertEquals("b1",ids[1])
        assertEquals(ids.take(2),interleave(groups,2))
    }

    @Test
    fun `alleen letterlijk bewijs binnen een openbaar veld telt`() {
        val hit = Hit(22,"kasteel","Het kasteel",kind="E")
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
