package nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.OntologyTablesRepository
import nl.vdzon.hkh.zoekproeftuin.inspection.model.PageQuery
import nl.vdzon.hkh.zoekproeftuin.inspection.model.TablePage
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

@Repository
@Profile("trial")
internal class PostgresOntologyTables(private val jdbc: JdbcClient) : OntologyTablesRepository {
    override val tables = setOf("ontology.type", "ontology.alias")

    override fun search(query: PageQuery): TablePage {
        require(query.table in tables)
        require(query.keys.keys.all { it.matches(Regex("[a-z_]+")) })
        val filter = query.keys.keys.joinToString(" and ") { "\"$it\"::text = ?" }
        val from = "from ${query.table}" + if (filter.isEmpty()) "" else " where $filter"
        val values = query.keys.values.toList()
        val total = jdbc.sql("select count(*) $from").params(values).query(Int::class.java).single()
        val rows = jdbc.sql("select * $from order by id limit ? offset ?")
            .params(values + query.size + query.offset)
            .query { row, _ -> (1..row.metaData.columnCount).map(row::getString) }.list()
        return TablePage(total, rows)
    }
}
