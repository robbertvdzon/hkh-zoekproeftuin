package nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.extraction.ReadingIndex
import nl.vdzon.hkh.zoekproeftuin.extraction.model.ReadingHit
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Component

/** Alleen actuele claims met volledige vindplaatsen. Geen interne toelichting of modelinvoer. */
@Component
internal class PublishedReadings(private val db: JdbcClient) : ReadingIndex {
    override fun findings(ids: List<Long>): List<ReadingHit> {
        if (ids.isEmpty()) return emptyList()
        return db.sql("""
            select c.document_id, c.id claim_id, c.description, c.kind, c.confidence, c.status,
                   c.passages::text, null::text reason, c.proof_status, c.modality
            from extraction.claim c join extraction.run r on c.run_id=r.id
            where r.status='gekozen' and c.status='proef' and c.proof_status='volledig'
              and c.document_id in (:ids)
            order by c.id
        """).param("ids", ids).query(ReadingHit::class.java).list().requireNoNulls()
    }
}
