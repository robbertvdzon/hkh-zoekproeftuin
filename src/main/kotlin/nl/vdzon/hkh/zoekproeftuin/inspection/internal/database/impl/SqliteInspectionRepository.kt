package nl.vdzon.hkh.zoekproeftuin.inspection.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.inspection.internal.database.SnapshotRepository
import nl.vdzon.hkh.zoekproeftuin.inspection.model.*
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Repository
import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet

@Repository
@org.springframework.context.annotation.Profile("!trial")
internal class SqliteInspectionRepository(
    @Value("\${hkh.inspection.path:prive/inspectie.sqlite}") private val file: String
) : SnapshotRepository {
    override fun catalog() = read { db ->
        val created = db.list("select created_at from snapshot") { getString(1) }.single()
        Snapshot(created, db.tables())
    }

    override fun search(query: PageQuery) = read { db ->
        require(query.page > 0 && query.size in setOf(10, 25, 50, 100))
        val table = requireNotNull(db.tables().find { it.name == query.table })
        val allowed = table.references.keys + "id"
        require(query.keys.keys.all { it in allowed })
        require(query.keys.values.all { it.isNotBlank() && it.length <= 100 })

        val from = filteredTable(table, query.keys.keys)
        val values = query.keys.values.toList()
        val total = db.list("select count(*) $from", values) { getInt(1) }.single()
        val offset = (query.page - 1L) * query.size
        val rows = db.list("select * $from order by id limit ? offset ?", values + query.size + offset) {
            table.columns.indices.map { getString(it + 1) }
        }
        TablePage(total, rows)
    }

    private fun filteredTable(table: SnapshotTable, keys: Set<String>): String {
        val from = "from \"${table.name}\""
        return if (keys.isEmpty()) from else from + keys.joinToString(" and ", " where ") { "\"$it\" = ?" }
    }

    private fun Connection.tables(): List<SnapshotTable> =
        list("select name from sqlite_master where type='table' order by name") { getString(1) }
            .filter { it.matches(Regex("[a-z_]+[.][a-z_]+")) }
            .map { name ->
                val columns = list("pragma table_info(\"$name\")") { getString("name") }
                val links = list("pragma foreign_key_list(\"$name\")") { getString("from") to getString("table") }
                SnapshotTable(name, columns, links.toMap())
            }

    private fun <T> read(action: (Connection) -> T): T? {
        val path = Path.of(file).toAbsolutePath()
        if (!Files.isRegularFile(path)) return null
        return DriverManager.getConnection("jdbc:sqlite:${path.toUri()}?mode=ro").use(action)
    }

    private fun <T> Connection.list(
        sql: String, parameters: List<Any> = emptyList(), row: ResultSet.() -> T
    ): List<T> = prepareStatement(sql).use { statement ->
        parameters.forEachIndexed { index, value -> statement.setObject(index + 1, value) }
        statement.executeQuery().use { result ->
            buildList { while (result.next()) add(result.row()) }
        }
    }
}
