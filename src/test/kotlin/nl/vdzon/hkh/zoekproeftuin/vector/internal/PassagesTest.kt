package nl.vdzon.hkh.zoekproeftuin.vector.internal

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class PassagesTest {
    @Test fun `ook de laatste regels en metadata blijven beschikbaar`() {
        val chunks = passages(linkedMapOf("title" to "Titel", "ocr" to "a".repeat(1093) + "📜" + "b".repeat(1700) + "slot"))
        assertTrue(chunks.first().startsWith("Titel\n"))
        assertTrue(chunks.last().endsWith("slot"))
        assertTrue(chunks.all { it.length <= 1100 && it == it.toByteArray().decodeToString() })
        assertTrue(chunks.any { "📜" in it })
    }
}
