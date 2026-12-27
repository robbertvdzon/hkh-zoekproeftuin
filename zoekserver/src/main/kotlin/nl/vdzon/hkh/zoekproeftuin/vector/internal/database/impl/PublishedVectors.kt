package nl.vdzon.hkh.zoekproeftuin.vector.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.vector.model.VectorHit
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Component

@Component
internal class PublishedVectors(private val db: JdbcClient) {
    fun indexed(model: String) = db.sql("""
        select distinct c.document_id from vector.chunk c
        join vector.embedding e on e.chunk_id=c.id where e.model=?
    """).param(model).query(Long::class.java).list().requireNoNulls().toSet()

    fun nearest(model: String, documents: List<Long>, vector: List<Double>) = db.sql("""
        with best as (
            select distinct on (c.document_id) c.document_id,c.content as passage,
                   1 - (e.embedding <=> cast(:vector as public.vector)) as score
            from vector.chunk c join vector.embedding e on c.id=e.chunk_id
            where e.model=:model and c.document_id in (:ids)
            order by c.document_id,score desc,c.position
        )
        select * from best order by score desc,document_id limit 50
    """).param("ids", documents).param("model", model).param("vector", vector.toString())
        .query(VectorHit::class.java).list().requireNoNulls()
}
