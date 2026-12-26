package nl.vdzon.hkh.zoekproeftuin.archive.internal.database.impl

import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.SnapshotReader
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.SnapshotRepository
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.model.*
import nl.vdzon.hkh.zoekproeftuin.archive.model.Document
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Repository

@Repository
internal class SqliteSnapshotRepository(
    @Value("\${hkh.archive.path:prive/p18/archief.sqlite}") private val file: String
) : SnapshotRepository {
    override fun readSnapshot(consume: (SnapshotReader) -> Unit) {
        val uri = Path.of(file).toAbsolutePath().toUri()
        DriverManager.getConnection("jdbc:sqlite:$uri?mode=ro").use { connection ->
            connection.autoCommit = false
            consume(Reader(connection))
        }
    }

    private class Reader(private val connection: Connection) : SnapshotReader {
        override fun completed() = rows("select key,version,stamp,selection from sources join runs using(key)") {
            it.getString(1) to Revision(it.getString(2), it.getString(3), it.getString(4))
        }.toMap()

        override fun read(id: String, revision: Revision): Snapshot {
            val doc = rows("select * from sources join runs using(key) where key=?", id) {
                Document(id, it.getString("collection"), it.getString("number"), revision.version,
                    it.getString("model"), it.getString("status"), it.getString("notes"),
                    it.getString("header"), it.getString("source"), it.getString("metadata"))
            }.single()
            return Snapshot(doc, revision, entities(id), facts(id), proofs(id))
        }

        // e0, e1, ... verwijzen naar de oorspronkelijke invoegvolgorde in SQLite.
        private fun entities(id: String) = rows("select * from entities where key=? order by rowid", id) {
            EntityRow(it.getString("localId"), it.getString("type"), it.getString("name"),
                it.getString("confidence"), it.getString("reason"))
        }

        private fun facts(id: String) = rows("select * from facts where key=? order by idx", id) {
            FactRow(it.getInt("idx"), it.getString("subject"), it.getString("predicate"),
                it.getString("object"), it.getString("value"), it.getString("whenText"),
                it.getString("confidence"), it.getString("reason"))
        }

        private fun proofs(id: String) = rows("""
            select owner,row_number() over(partition by owner order by seq,p.key) - 1 as position,
                   fragment,quote,json_extract(p.value,'$[0]') as first_pos,
                   json_extract(p.value,'$[1]') as last_pos
            from evidence e, json_each(e.locations) p where e.key=?
        """.trimIndent(), id) {
            ProofRow(it.getString("owner"), it.getInt("position"), it.getInt("fragment"),
                it.getString("quote"), it.getInt("first_pos"), it.getInt("last_pos"))
        }

        private fun <T> rows(sql: String, id: String? = null, map: (ResultSet) -> T): List<T> =
            connection.prepareStatement(sql).use { statement ->
                if (id != null) statement.setString(1, id)
                statement.executeQuery().use { result ->
                    buildList { while (result.next()) add(map(result)) }
                }
            }
    }
}
