package nl.vdzon.hkh.zoekproeftuin.vector.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.vector.internal.database.VectorRepository
import nl.vdzon.hkh.zoekproeftuin.vector.model.VectorHit
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
@Profile("trial")
internal class PostgresVectors(private val db: JdbcClient) : VectorRepository {
    override fun indexed(model: String) = db.sql("""
        select distinct c.document_id from vector.chunk c
        join vector.embedding e on e.chunk_id=c.id where e.model=?
    """).param(model).query(Long::class.java).list().requireNoNulls().toSet()

    @Transactional
    override fun insert(document: Long, model: String, chunks: List<String>, vectors: List<List<Double>>) {
        require(chunks.size == vectors.size && vectors.all { it.size == 1024 })
        chunks.forEachIndexed { index, text ->
            db.sql("""
                with inserted as (
                    insert into vector.chunk(document_id,position,content) values (?,?,?)
                    on conflict(document_id,position) do update set content=excluded.content
                    where vector.chunk.content=excluded.content returning id
                )
                insert into vector.embedding(chunk_id,model,embedding)
                select id,?,cast(? as public.vector) from inserted
            """).params(document, index, text, model, vectors[index].toString()).update().also { check(it == 1) }
        }
    }

    override fun nearest(model: String, documents: List<Long>, vector: List<Double>) = db.sql("""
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
