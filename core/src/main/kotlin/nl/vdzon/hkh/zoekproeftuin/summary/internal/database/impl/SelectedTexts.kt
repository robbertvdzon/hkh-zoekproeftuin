package nl.vdzon.hkh.zoekproeftuin.summary.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.summary.CompactTexts
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Component
import org.springframework.context.annotation.Profile

@Component
@Profile("trial")
internal class SelectedTexts(private val db: JdbcClient) : CompactTexts {
    private val selected = """
        from summary.summary s
        join summary.run r on r.id=s.run_id and r.document_id=s.document_id
        join extraction.run x on x.id=r.extraction_run_id and x.document_id=s.document_id
        where r.status='gekozen' and x.status='gekozen'
    """
    private val body = "concat_ws(chr(31),s.summary,s.compressed_text)"

    override fun read(ids: Collection<Long>): Map<Long, String> {
        if (ids.isEmpty()) return emptyMap()
        return db.sql("select s.document_id,s.compressed_text $selected and s.document_id in (:ids)")
            .param("ids", ids).query { rs, _ -> rs.getLong(1) to rs.getString(2).orEmpty() }
            .list().toMap().filterValues { it.isNotBlank() }
    }

    override fun searchable() = db.sql("select s.document_id,$body $selected")
        .query { rs, _ -> rs.getLong(1) to rs.getString(2) }.list().toMap()

    override fun fuzzy(terms: List<String>) = db.sql("""
        with texts as materialized (select s.document_id,public.hkh_spelling($body) body $selected),
        scores as materialized (
            select document_id,strict_word_similarity(word,body) weight
            from texts cross join unnest(string_to_array(?, ' ')) word
        )
        select document_id,sum(weight) from scores where weight >= 0.48 group by document_id
        """).param(terms.distinct().joinToString(" "))
        .query { rs, _ -> rs.getLong(1) to rs.getDouble(2) }.list().toMap()
}
