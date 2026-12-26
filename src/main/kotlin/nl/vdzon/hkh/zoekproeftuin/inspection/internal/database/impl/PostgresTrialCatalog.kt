package nl.vdzon.hkh.zoekproeftuin.inspection.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.inspection.internal.database.TrialCatalogRepository
import nl.vdzon.hkh.zoekproeftuin.inspection.model.SnapshotTable
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

@Repository
@Profile("trial")
internal class PostgresTrialCatalog(private val jdbc: JdbcClient) : TrialCatalogRepository {
    override fun describe(tables: Set<String>): List<SnapshotTable> {
        val columns = jdbc.sql(COLUMNS).param("tables", tables)
            .query { row, _ -> row.getString("source_table") to row.getString("column_name") }
            .list().groupBy({ it.first }, { it.second })
        val references = jdbc.sql(REFERENCES).param("tables", tables)
            .query { row, _ ->
                row.getString("source_table") to (row.getString("source_key") to row.getString("target_table"))
            }.list().groupBy({ it.first }, { it.second })
        return columns.map { (name, keys) ->
            SnapshotTable(name, keys, references[name].orEmpty().toMap().filterValues { it in tables })
        }
    }

    private companion object {
        const val COLUMNS = """
            select table_schema || '.' || table_name source_table, column_name
            from information_schema.columns
            where table_schema || '.' || table_name in (:tables)
            order by source_table, ordinal_position
        """

        // Bij (run_id, document_id) → run(id, document_id) wijst alleen run_id naar run.id.
        const val REFERENCES = """
            select distinct fk.table_schema || '.' || fk.table_name source_table,
                   fk.column_name source_key, pk.table_schema || '.' || pk.table_name target_table
            from information_schema.referential_constraints ref
            join information_schema.key_column_usage fk
              on (fk.constraint_schema, fk.constraint_name) = (ref.constraint_schema, ref.constraint_name)
            join information_schema.key_column_usage pk
              on (pk.constraint_schema, pk.constraint_name) = (ref.unique_constraint_schema, ref.unique_constraint_name)
             and pk.ordinal_position = fk.position_in_unique_constraint
            where fk.table_schema || '.' || fk.table_name in (:tables) and pk.column_name = 'id'
        """
    }
}
