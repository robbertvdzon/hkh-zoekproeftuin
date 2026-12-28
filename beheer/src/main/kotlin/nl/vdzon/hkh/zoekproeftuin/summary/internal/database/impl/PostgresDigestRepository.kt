package nl.vdzon.hkh.zoekproeftuin.summary.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.summary.internal.database.DigestRepository
import nl.vdzon.hkh.zoekproeftuin.summary.model.*
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
@Profile("trial")
internal class PostgresDigestRepository(private val db: JdbcClient) : DigestRepository {
    @Transactional
    override fun save(input: DigestInput) {
        val digest = input.digest
        db.sql("update summary.run set status='vervangen' where document_id=? and status='gekozen'")
            .param(digest.documentId).update()
        val run = db.sql("""
            insert into summary.run(document_id,method,model,prompt_version,extraction_run_id,status)
            values (?,?,?,?,?,'gekozen') returning id
        """).params(digest.documentId, input.method, input.model, input.prompt, input.extractionRunId).query(Long::class.java).single()
        db.sql("insert into summary.summary(document_id,run_id,summary,compressed_text) values(?,?,?,?)")
            .params(digest.documentId, run, digest.summary, digest.compressedText).update()
    }

    override fun search(query: String, current: List<Long>): List<Digest> {
        if (current.isEmpty()) return emptyList()
        return db.sql("""
            select s.* from summary.summary s join summary.run r on r.id=s.run_id
            where r.status='gekozen' and s.document_id in (:ids)
              and public.hkh_contains(s.summary || chr(31) || s.compressed_text, :q)
            order by s.document_id desc limit 100
        """).param("ids",current).param("q",query).query(Digest::class.java).list().requireNoNulls()
    }
}
