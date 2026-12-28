package nl.vdzon.hkh.zoekproeftuin.vector.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.vector.internal.database.LabRepository
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

@Repository
@Profile("trial")
internal class PostgresLab(private val db: JdbcClient) : LabRepository {
    override fun counts(model: String) = db.sql("""
        select c.document_id,count(*) from vector.chunk c join vector.embedding e on e.chunk_id=c.id
        where e.model=? group by c.document_id
    """).param(model).query { row, _ -> row.getLong(1) to row.getInt(2) }.list().toMap()

    override fun centroid(model: String, ids: List<Long>, words: List<String>, seeds: Int): List<Double>? {
        val value = db.sql("""
            with candidates as (
                select e.embedding, c.id, ts_rank(to_tsvector('simple',public.hkh_spelling(c.content)), q) score
                from vector.chunk c join vector.embedding e on e.chunk_id=c.id
                cross join to_tsquery('simple',:terms) q
                where e.model=:model and c.document_id in (:ids)
            )
            select avg(embedding)::text from
              (select embedding from candidates where score>0 order by score desc,id limit :n) best
        """).param("model",model).param("ids",ids).param("terms",words.joinToString(" | "))
            .param("n", seeds).query(String::class.java).optional().orElse(null) ?: return null
        return value.removeSurrounding("[", "]").split(',').map(String::toDouble)
    }

    override fun clear(model: String, ids: List<Long>) {
        db.sql("lock table vector.embedding in share row exclusive mode").update()
        db.sql("""
            delete from vector.embedding e using vector.chunk c
            where e.chunk_id=c.id and e.model=:model and c.document_id in (:ids)
        """).param("model",model).param("ids",ids).update()
    }
}
