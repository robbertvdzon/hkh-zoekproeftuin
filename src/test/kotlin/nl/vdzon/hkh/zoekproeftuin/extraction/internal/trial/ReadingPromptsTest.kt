package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ExtractionRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock

class ReadingPromptsTest {
    @Test
    fun eachCollectionGetsOnlyItsOwnInstructions() {
        val prompts = ReadingPrompts(mock(Ontology::class.java), mock(ExtractionRepository::class.java))
        val names = listOf("artikelen", "archief", "beeldbank", "bidprent", "library", "objecten", "transcripties")
        val rules = names.associateWith {
            requireNotNull(javaClass.getResource("/prompts/extraction/collections/$it.txt")).readText().trim()
        }
        for (name in names) {
            val text = prompts.build(name)
            assertEquals(listOf(name), rules.filterValues { it in text }.keys.toList())
            assertTrue(text.contains("compressed"))
            assertTrue(text.contains("quotes"))
        }
        assertThrows(IllegalArgumentException::class.java) { prompts.build("../instructions") }
    }
}
