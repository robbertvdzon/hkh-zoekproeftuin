package nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.CallRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.PendingCall
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Reservation
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Usage
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

/** Bewaart aanvragen vóór verzending en verbruik zodra de provider antwoordt. */
@Repository
internal class JdbcCallRepository(private val db: JdbcTemplate) : CallRepository {
    /** Ook na een crash blokkeert een onbevestigde betaling een volgende aanvraag. */
    override fun pending(): PendingCall = db.queryForObject("""
        select case
            when min(created_at) < now() - interval '10 minutes' then 'OVERDUE'
            when count(*) > 0 then 'BUSY'
            else 'NONE'
        end from ontology.ontology_call where status='BUSY'
    """) { row, _ -> PendingCall.valueOf(row.getString(1)) }!!

    override fun reserve(queryId: String, request: Reservation): Long = db.queryForObject("""
        insert into ontology.ontology_call(query_id,position,model,request,reserved)
        values (?::uuid,?,?,?::jsonb,?) returning id
    """, Long::class.java, queryId, request.position, request.model.code, request.body, request.amount)!!

    override fun recordResponse(id: Long, response: String, usage: Usage) {
        db.update("""
            update ontology.ontology_call set response=?::jsonb,duration_ms=?,tokens_in=?,tokens_out=?,cost=?,reserved=0 where id=?
        """, response, usage.durationMs, usage.input, usage.output, usage.cost, id)
    }

    override fun fail(id: Long) {
        db.update("update ontology.ontology_call set status='FAILED' where id=?", id)
    }

    override fun complete(id: Long) {
        db.update("update ontology.ontology_call set status='DONE' where id=?", id)
    }
}
