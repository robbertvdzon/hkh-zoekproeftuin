package nl.vdzon.hkh.zoekproeftuin

import nl.vdzon.hkh.zoekproeftuin.inspection.api.QueryTraceFilter
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.slf4j.MDC
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse

class QueryTraceTest {
    @Test
    fun `iedere aanvraag krijgt een eigen logcontext die ook bij fouten verdwijnt`() {
        val filter = QueryTraceFilter()
        val ids = mutableSetOf<String>()
        repeat(2) {
            val response = MockHttpServletResponse()
            assertThrows(IllegalStateException::class.java) {
                filter.doFilter(MockHttpServletRequest(), response) { _, _ ->
                    val id = requireNotNull(response.getHeader("X-Query-Id"))
                    assertEquals(id, MDC.get("queryId"))
                    ids.add(id)
                    error("Gesimuleerde databasefout")
                }
            }
            assertNull(MDC.get("queryId"))
        }
        assertEquals(2, ids.size)
    }
}
