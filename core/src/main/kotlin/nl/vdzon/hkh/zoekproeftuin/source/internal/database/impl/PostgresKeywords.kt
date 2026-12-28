package nl.vdzon.hkh.zoekproeftuin.source.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.source.internal.database.KeywordRepository
import nl.vdzon.hkh.zoekproeftuin.source.model.TextHit
import nl.vdzon.hkh.zoekproeftuin.source.internal.KeywordIndex
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
@Profile("trial")
internal class PostgresKeywords(
    private val db: JdbcTemplate,
    private val observer: nl.vdzon.hkh.zoekproeftuin.inspection.QueryObserver? = null
) : KeywordRepository {
    private var snapshot: Pair<List<String>, KeywordIndex>? = null

    override fun rank(texts: Map<Long, String>, words: List<String>) = KeywordIndex(texts).search(words)

    override fun exact(words: List<String>): List<TextHit> {
        if (words.isEmpty()) return emptyList()
        return currentIndex().search(words)
    }

    // Controleer ook intrekkingen en wijzigingen binnen een versie. Lees alleen openbare data.
    @Synchronized
    private fun currentIndex(): KeywordIndex {
        val visible = "${PostgresPublicDocuments.fromPublic} where ${PostgresPublicDocuments.latest}"
        val versionSql = "select d.id, d.xmin::text $visible order by d.id"
        val versions = db.query(versionSql) { row, _ -> "${row.getLong(1)}:${row.getString(2)}" }
        observer?.rows(versionSql, emptyList(), versions)
        snapshot?.let { (previous, index) -> if (previous == versions) return index }

        val sql = "select d.id, d.xmin::text, ${PostgresPublicDocuments.searchText} $visible order by d.id"
        val loaded = mutableListOf<String>()
        val documents = db.query(sql) { row, _ ->
            loaded.add("${row.getLong(1)}:${row.getString(2)}")
            row.getLong(1) to row.getString(3)
        }.toMap()
        observer?.rows(sql, emptyList(), documents.keys.toList())
        val index = KeywordIndex(documents)
        snapshot = loaded to index
        return index
    }

    override fun fuzzy(words: List<String>): List<TextHit> {
        if (words.isEmpty()) return emptyList()
        val sql = """
            with terms as (
                select distinct word
                from unnest(string_to_array(?, ' ')) word
            ), documents as materialized (
                select d.id,public.hkh_spelling(${PostgresPublicDocuments.searchText}) body
                ${PostgresPublicDocuments.fromPublic} where ${PostgresPublicDocuments.latest}
            ), scores as materialized (
                select id,word,strict_word_similarity(word,body) as weight from documents cross join terms
            )
            select id,sum(weight),string_agg(word,', ' order by word)
            from scores where weight >= 0.48 group by id order by 2 desc,id
        """
        val parameter = words.joinToString(" ")
        return db.query(sql, { row, _ -> TextHit(row.getLong(1),row.getDouble(2),row.getString(3)) }, parameter)
            .also { observer?.rows(sql, listOf(parameter), it) }
    }
}
