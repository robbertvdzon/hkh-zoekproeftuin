package nl.vdzon.hkh.zoekproeftuin

import nl.vdzon.hkh.zoekproeftuin.inspection.TableOwner
import nl.vdzon.hkh.zoekproeftuin.inspection.internal.TrialTableService
import nl.vdzon.hkh.zoekproeftuin.inspection.internal.database.TrialCatalogRepository
import nl.vdzon.hkh.zoekproeftuin.inspection.model.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class TrialInspectionTest {
    private val source = object : TableOwner {
        override val tables = setOf("source.document")
        override fun search(query: PageQuery) = TablePage(1, listOf(listOf("101", query.keys["record_id"])))
    }

    private val metadata = object : TrialCatalogRepository {
        override fun describe(tables: Set<String>) = tables.map {
            SnapshotTable(it, listOf("id", "record_id", "title"), mapOf("record_id" to "source.record"))
        }
    }

    private val service = TrialTableService(metadata, listOf(source))
    private val query = PageQuery("source.document", 1, 25, mapOf("record_id" to "17"))

    @Test
    fun `actuele rijen komen van de eigenaar en er is geen tijdstip van een kopie`() {
        assertNull(service.catalog().createdAt)
        assertEquals("17", service.search(query).rows.single()[1])
    }

    @Test
    fun `alleen bestaande sleutels en begrensde paginas bereiken de eigenaar`() {
        listOf(
            query.copy(table = "public.document"),
            query.copy(keys = mapOf("title" to "titel")),
            query.copy(keys = mapOf("record_id" to "")),
            query.copy(page = 0),
            query.copy(size = 101)
        ).forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) { service.search(invalid) }
        }
    }
}
