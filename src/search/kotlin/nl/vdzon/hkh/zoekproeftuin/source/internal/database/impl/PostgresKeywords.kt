package nl.vdzon.hkh.zoekproeftuin.source.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.source.internal.database.KeywordRepository
import nl.vdzon.hkh.zoekproeftuin.source.model.TextHit
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
@Profile("trial")
internal class PostgresKeywords(
    private val db: JdbcTemplate,
    private val observer: nl.vdzon.hkh.zoekproeftuin.inspection.QueryObserver? = null
) : KeywordRepository {
    override fun exact(words: List<String>) = rank(words, """
        case when lexemes @@ term then 1 + ts_rank(lexemes,term,32) * 0.1 else 0 end
    """)

    override fun fuzzy(words: List<String>) = rank(words, "strict_word_similarity(word,body)")

    private fun rank(words: List<String>, score: String): List<TextHit> {
        if (words.isEmpty()) return emptyList()
        val sql = """
            with terms as (
                select distinct word, plainto_tsquery('simple',word) term
                from unnest(string_to_array(?, ' ')) word
            ), documents as materialized (
                select d.id,public.hkh_spelling(${PostgresPublicDocuments.searchText}) body
                ${PostgresPublicDocuments.fromPublic} where ${PostgresPublicDocuments.latest}
            ), indexed as (
                select id,body,to_tsvector('simple',body) lexemes from documents
            ), scores as materialized (
                select id,word,$score as weight from indexed cross join terms
            )
            select id,sum(weight),string_agg(word,', ' order by word)
            from scores where weight >= 0.48 group by id order by 2 desc,id limit 50
        """
        val parameter = words.joinToString(" ")
        return db.query(sql, { row, _ -> TextHit(row.getLong(1),row.getDouble(2),row.getString(3)) }, parameter)
            .also { observer?.rows(sql, listOf(parameter), it) }
    }
}
