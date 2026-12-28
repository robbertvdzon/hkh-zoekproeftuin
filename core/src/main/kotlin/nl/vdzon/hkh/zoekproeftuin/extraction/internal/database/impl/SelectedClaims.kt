package nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.extraction.FactTexts
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Component
import org.springframework.context.annotation.Profile

@Component
@Profile("trial")
internal class SelectedClaims(private val db: JdbcClient) : FactTexts {
    override fun passages(ids: Collection<Long>): Map<Long,String> {
        if (ids.isEmpty()) return emptyMap()
        return db.sql("""
            select c.document_id,string_agg(distinct p->>'quote',chr(10) order by p->>'quote')
            from extraction.claim c join extraction.run r on r.id=c.run_id and r.document_id=c.document_id
            cross join lateral jsonb_array_elements(c.passages::jsonb) p
            where r.status='gekozen' and c.status='proef' and c.proof_status='volledig'
              and c.document_id in (:ids)
            group by c.document_id
        """).param("ids", ids).query { rs, _ -> rs.getLong(1) to rs.getString(2).orEmpty() }.list().toMap()
    }

    override fun searchable() = db.sql("""
        select c.document_id,string_agg(c.description,chr(31) order by c.id)
        from extraction.claim c join extraction.run r on r.id=c.run_id and r.document_id=c.document_id
        where r.status='gekozen' and c.status='proef' and c.proof_status='volledig'
        group by c.document_id
    """).query { rs, _ -> rs.getLong(1) to rs.getString(2) }.list().toMap()
}
