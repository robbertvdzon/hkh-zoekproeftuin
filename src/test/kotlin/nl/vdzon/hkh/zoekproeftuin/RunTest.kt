package nl.vdzon.hkh.zoekproeftuin

import nl.vdzon.hkh.zoekproeftuin.ontology.model.OntologyProgress
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Run
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class RunTest {
    private val progress = OntologyProgress(
        state = "RUNNING", processed = 0, planned = 5, interval = 3,
        budget = 100, spent = 30, reserved = 20,
        tokensIn = 0, tokensOut = 0, elapsedMs = 0, issue = null
    )

    @Test
    fun `controleer elk interval en de laatste onvolledige groep precies eenmaal`() {
        fun due(processed: Int, reviewed: Int) = Run(progress.copy(processed = processed), reviewed).reviewDue
        assertFalse(due(0, 0))
        assertFalse(due(2, 0))
        assertTrue(due(3, 0))
        assertFalse(due(3, 3))
        assertTrue(due(5, 3))
        assertFalse(due(5, 5))
    }

    @Test
    fun `een lopende reservering telt mee en de grens zelf is toegestaan`() {
        val run = Run(progress, reviewed = 0)
        assertTrue(run.canReserve(50))
        assertFalse(run.canReserve(51))
    }
}
