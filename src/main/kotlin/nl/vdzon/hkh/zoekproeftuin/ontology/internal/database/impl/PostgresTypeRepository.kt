package nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.TypeRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.model.ArchiveType
import nl.vdzon.hkh.zoekproeftuin.ontology.model.TypeKind
import nl.vdzon.hkh.zoekproeftuin.ontology.model.TypeQuery
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import java.sql.ResultSet

@Repository
internal class PostgresTypeRepository(private val db: JdbcTemplate) : TypeRepository {
    private val reader = RowMapper { row, _ ->
        ArchiveType(
            row.getString("id"), TypeKind.valueOf(row.getString("kind")), row.getString("name"),
            row.terms("aliases"), row.getString("definition"), row.getString("direction"),
            row.terms("inverse"), row.getInt("trial"), row.getInt("source_count")
        )
    }

    override fun all(kind: TypeKind): List<ArchiveType> =
        db.query("$CATALOG WHERE kind = ? ORDER BY lower(name), id", reader, kind.name)

    override fun search(query: TypeQuery): List<ArchiveType> {
        val kind = query.kind?.name.orEmpty()
        val text = query.text.trim()
        return db.query("""
            $CATALOG
            WHERE (? = '' OR kind = ?)
              AND EXISTS (
                  SELECT FROM unnest(ARRAY[id, name] || aliases || inverse) term
                  WHERE strpos(lower(term), lower(?)) > 0
              )
            ORDER BY lower(name), id LIMIT ? OFFSET ?
        """, reader, kind, kind, text, query.limit, query.offset)
    }

    private fun ResultSet.terms(column: String) = (getArray(column).array as Array<*>).map { it as String }

    private companion object {
        const val CATALOG = """
            SELECT * FROM (
                SELECT 'E' AS kind, e.*, NULL::text AS direction, ARRAY[]::text[] AS inverse
                FROM ontology.entity_type e
                UNION ALL
                SELECT 'G', g.*, NULL::text, ARRAY[]::text[] FROM ontology.event_type g
                UNION ALL
                SELECT 'R', r.* FROM ontology.relation_type r
            ) catalog
        """
    }
}
