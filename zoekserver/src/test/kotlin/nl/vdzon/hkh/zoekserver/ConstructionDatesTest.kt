package nl.vdzon.hkh.zoekserver

import nl.vdzon.hkh.zoekproeftuin.article.internal.ConstructionDates
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ConstructionDatesTest {
    private val question = "Wanneer is de Lentekerk gebouwd?"
    private fun doc(text: String) = TrialDocument(1, "test", "1", null, mapOf("ocr" to text))

    @Test
    fun `twee dateringen in een boekje behouden hetzelfde bronnummer`() {
        val photo = doc("De Lente Kerk gezien vanaf het plein, gebouwd tussen 1908-1911.")
        val guide = doc("De Lentekerk De kerk van de parochie van H. Lente werd in 1911 gebouwd.\nHet dorp Zomerkerk groeide snel.\nDe kerk werd in 1910-11 gebouwd.")
        val dates = ConstructionDates.find(question, listOf(photo, guide))
        assertEquals(setOf("1908–1911","1911","1910–1911"), dates.map { it.date }.toSet())
        assertEquals(listOf(1,2,2),dates.map { it.proof.source })
        assertTrue(dates.last().proof.quote in guide.fields.getValue("ocr"))
    }

    @Test
    fun `andere kerk toren en losse jaartallen blijven buiten de vergelijking`() {
        val results = ConstructionDates.find(question, listOf(
            doc("De Lentekerk werd in 1900 gebouwd. De Winterkerk werd in 1930 gebouwd. De kerk werd in 1929-30 gebouwd."),
            doc("De toren naast de Lentekerk is hersteld in 1910. De school is gebouwd in 1922."),
            doc("De Lentekerk werd niet in 1920 gebouwd."),
            doc("De Lentekerk is gebouwd in 1900. De toren werd in 1912 gebouwd.")
        ))
        assertEquals(listOf("1900","1900"), results.map { it.date })
        assertTrue(ConstructionDates.find("Wie heeft de Lentekerk gebouwd?", listOf(doc("Lentekerk gebouwd in 1911"))).isEmpty())
    }
}
