package nl.vdzon.hkh.zoekproeftuin.inspection.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.inspection.internal.database.CatalogRepository
import nl.vdzon.hkh.zoekproeftuin.inspection.model.DatabaseTable
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
internal class PostgresDatabaseCatalog(private val jdbc: JdbcClient) : CatalogRepository {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional(readOnly = true)
    override fun listTables(): List<DatabaseTable> {
        log.info("stap=catalogus_lezen bron=information_schema.tables")
        log.debug("sql={}", LIST_TABLES.trim().lines().joinToString(" ") { it.trim() })
        return jdbc.sql(LIST_TABLES)
            .query { row, _ -> DatabaseTable(row.getString("table_schema"), row.getString("table_name")) }
            .list()
    }

    private companion object {
        const val LIST_TABLES = """
            SELECT table_schema, table_name
            FROM information_schema.tables
            WHERE table_type = 'BASE TABLE'
              AND table_schema <> 'information_schema'
              AND table_schema !~ '^pg_'
            ORDER BY table_schema, table_name
        """
    }
}
