package nl.vdzon.hkh.zoekproeftuin

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.EvidenceCheck
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.MemorialDates
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.Proposal
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceRecord
import nl.vdzon.hkh.zoekproeftuin.source.internal.ExportLayout
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ExtractionTest {
    private val quote = "Noor opende in 1923 een bakkerij."
    private val fact = Proposal("Noor", "opende", "een bakkerij", 1923, "certain", quote)
    private val article = SourceRecord("artikelen/007", "Opening", quote, mapOf(6 to "Zie $quote"))

    @Test
    fun `bewaar letterlijke vindplaats zonder normalisatie`() {
        val claim = EvidenceCheck.assess(article, fact)
        assertEquals("QUOTED", claim.status)
        assertEquals(6, claim.fieldIndex)
        assertEquals(4, claim.startOffset)
    }

    @Test
    fun `herhaalde of bewerkte citaten krijgen geen gegokte vindplaats`() {
        for (text in listOf("$quote $quote", quote.replace(" ", "<br>"))) {
            val claim = EvidenceCheck.assess(article.copy(fields = mapOf(6 to text)), fact)
            assertNull(claim.fieldIndex)
            assertEquals("REVIEW", claim.status)
        }
    }

    @Test
    fun `een letterlijk fragment met een ander jaar of persoon vraagt controle`() {
        for (changed in listOf(fact.copy(year = 192), fact.copy(subject = "Sam"), fact.copy(objectValue = ""))) {
            assertEquals("REVIEW", EvidenceCheck.assess(article, changed).status)
        }
    }

    private fun dates(birth: String, death: String) = MemorialDates().extractDates(
        SourceRecord("bidprent/03", "Noor", "", mapOf(8 to birth, 22 to death))
    )

    @Test
    fun `behoud het bewijs bij conversie naar ISO en sla lege velden over`() {
        val claim = dates("1-02-1900", "").single()
        assertEquals("1900-02-01", claim.objectValue)
        assertEquals("1-02-1900", claim.evidence)
        assertTrue(MemorialDates().extractDates(article).isEmpty())
    }

    @Test
    fun `ontbrekende dag en ongeldige schrikkeldag worden niet aangevuld`() {
        assertTrue(dates("29-02-1900", "??-02-2000").all { it.status == "REVIEW" })
        assertEquals("FIELD", dates("29-02-2000", "").single().status)
    }

    @Test
    fun `onmogelijke volgorde markeert beide datums`() {
        assertEquals(listOf("REVIEW", "REVIEW"), dates("1-1-1910", "1-1-1900").map { it.status })
    }

    @Test
    fun `leesversie behoudt voorloopnullen en originele tekst blijft afzonderlijk beschikbaar`() {
        val fields = MutableList(35) { "" }
        fields[2] = "007"
        fields[5] = "Titel"
        fields[6] = "A<br>B"
        fields[10] = "beheer"
        val result = ExportLayout.ARTIKELEN.parse(fields.joinToString("\t"))
        assertEquals("artikelen/007", result.id)
        assertEquals("Titel\nA B", result.text)
        assertEquals("A<br>B", result.fields[6])
        assertFalse(result.fields.containsKey(10))
        assertThrows(IllegalArgumentException::class.java) { ExportLayout.ARTIKELEN.parse("te kort") }
    }
}
