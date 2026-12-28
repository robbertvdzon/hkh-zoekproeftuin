package nl.vdzon.hkh.zoekproeftuin

import nl.vdzon.hkh.zoekproeftuin.inspection.internal.database.impl.SqliteInspectionRepository
import nl.vdzon.hkh.zoekproeftuin.inspection.model.PageQuery
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.sql.DriverManager

class InspectionTest {
    @Test
    fun `filters volgen alleen echte sleutels en pagina's overlappen niet`(@TempDir dir: Path) {
        val path = dir.resolve("test.sqlite")
        val repository = SqliteInspectionRepository(path.toString())
        assertNull(repository.catalog())
        DriverManager.getConnection("jdbc:sqlite:$path").use { db ->
            db.createStatement().use {
                it.execute("create table snapshot(created_at text)")
                it.execute("insert into snapshot values ('2026-01-01')")
                it.execute("create table 'source.document'(id integer primary key)")
                it.execute("insert into 'source.document' values(1),(2)")
                it.execute("create table 'extraction.entity'(id integer primary key, document_id integer references 'source.document', name text)")
                for (id in 1..22) it.execute("insert into 'extraction.entity' values ($id, ${id % 2 + 1}, null)")
            }
        }
        val table = repository.catalog()!!.tables.first()
        assertEquals("source.document", table.references["document_id"])
        val page = PageQuery(table.name, 2, 10, mapOf("document_id" to "1"))
        val result = repository.search(page)!!
        assertEquals(11, result.total)
        assertEquals(listOf("22", "1", null), result.rows.single())
        assertThrows(IllegalArgumentException::class.java) { repository.search(page.copy(table = "snapshot")) }
        assertThrows(IllegalArgumentException::class.java) { repository.search(page.copy(size = 101)) }
        assertThrows(IllegalArgumentException::class.java) { repository.search(page.copy(keys = mapOf("name" to "x"))) }
        assertEquals(0, repository.search(page.copy(keys = mapOf("id" to "1 OR 1=1")))!!.total)
    }
}
