package nl.vdzon.hkh.zoekproeftuin.source.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.source.model.LocationFields
import nl.vdzon.hkh.zoekproeftuin.source.internal.PublicColumns
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.PublicDocumentRepository
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository

@Repository
@Profile("server")
class PostgresPublicDocuments(
    private val db: JdbcTemplate,
    private val observer: nl.vdzon.hkh.zoekproeftuin.inspection.QueryObserver? = null
) : PublicDocumentRepository {
    override fun locations(): Map<Long, LocationFields> {
        val sql = "select d.id,d.place,d.street,d.district,d.resting_place $fromPublic where $latest"
        return db.query(sql) { row, _ ->
            row.getLong(1) to LocationFields(
                row.getString(2), row.getString(3), row.getString(4), row.getString(5))
        }.toMap()
    }

    override fun current(collection: String): List<Long> {
        val sql = "SELECT d.id $fromPublic WHERE $latest AND r.collection=? ORDER BY r.number"
        return db.queryForList(sql, Long::class.java, collection)
            .also { observer?.rows(sql, listOf(collection), it) }
    }

    override fun subjects(name: String, person: Boolean, viaPartner: Boolean): List<TrialDocument> {
        val key = when {
            viaPartner -> "concat_ws(' ', d.spouse_first_names, d.spouse_surname)"
            person -> "concat_ws(' ', d.first_names, d.surname)"
            else -> "d.title"
        }
        val collection = if (person || viaPartner) "and r.collection='bidprent'" else ""
        val sql = """
            SELECT d.id, $columns, r.collection, r.number $fromPublic
            WHERE $latest $collection AND lower(trim($key)) = lower(?)
            ORDER BY d.id LIMIT 2
        """
        return db.query(sql, reader, name).also { observer?.rows(sql, listOf(name), it.map { doc -> doc.id }) }
    }

    override fun currentById(ids: Collection<Long>): Map<Long,TrialDocument> {
        if (ids.isEmpty()) return emptyMap()
        val sql = "select d.id, $columns, r.collection, r.number $fromPublic where $latest and d.id=any(?)"
        return db.query(sql,reader,ids.toTypedArray()).associateBy { it.id }
    }

    override fun findCurrent(id: Long) = readVersion(id, latest)

    override fun find(id: Long) = readVersion(id, """
        EXISTS (SELECT 1 FROM source.document current_doc
                WHERE current_doc.record_id=d.record_id AND ${visible("current_doc")}
                AND ${isLatest("current_doc")})
    """)

    private fun readVersion(id: Long, allowed: String): TrialDocument? {
        val sql = """
            SELECT d.id, $columns, r.collection, r.number $fromPublic
            WHERE d.id=? AND ($allowed)
        """
        return db.query(sql, reader, id).also { observer?.rows(sql, listOf(id), it) }.singleOrNull()
    }

    override fun search(query: String, offset: Int) = db.query("""
        SELECT d.id, $columns, r.collection, r.number $fromPublic WHERE $latest
        AND public.hkh_contains(concat_ws(chr(31), r.number, $searchText), ?)
        ORDER BY r.collection, r.number LIMIT 100 OFFSET ?
    """, reader, query, offset)

    companion object {
        val columns = PublicColumns.publicNames.joinToString { "d.$it" }
        val publicText = text("d")
        private fun text(alias: String) = "concat_ws(' ', " + PublicColumns.publicNames.joinToString { "$alias.$it" } + ")"
        // Een letter aan het einde van een veld mag geen clubnaam vormen met het volgende veld.
        val searchText = "concat_ws(chr(31), " + PublicColumns.publicNames.joinToString { "d.$it" } + ")"
        val fromPublic = """
            FROM source.document d JOIN source.record r ON r.id=d.record_id
            AND ${visible("d")}
        """
        private fun visible(alias: String) = """
            $alias.internet_publication ~ '^[1-9][0-9]{3,4}$'
            AND ${text(alias)} !~* '@|https?://|www[.]'
        """
        val latest = isLatest("d")
        private fun isLatest(alias: String) = """
            NOT EXISTS (SELECT 1 FROM source.document later
                        WHERE later.record_id=$alias.record_id AND later.version>$alias.version)
        """

        val reader = RowMapper { row, _ ->
            val fields = PublicColumns.publicNames.mapNotNull { name ->
                row.getString(name)?.takeIf(String::isNotBlank)?.let { name to it }
            }.toMap()
            val title = fields["title"] ?: listOfNotNull(fields["first_names"], fields["surname"])
                .joinToString(" ").ifBlank { null }
            TrialDocument(row.getLong("id"), row.getString("collection"), row.getString("number"), title, fields)
        }
    }
}
