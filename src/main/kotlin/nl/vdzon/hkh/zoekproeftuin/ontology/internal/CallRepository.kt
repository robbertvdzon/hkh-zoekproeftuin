package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

internal data class Reservation(val position: Int, val model: Model, val body: String) {
    val amount = model.reserve(body)
}

internal data class Usage(val input: Int, val output: Int, val cost: Long, val durationMs: Long)

internal enum class PendingCall { NONE, BUSY, OVERDUE }

/** Bewaart aanvragen vóór verzending en verbruik zodra de provider antwoordt. */
@Repository
internal class CallRepository(private val db: JdbcTemplate) {
    /** Ook na een crash blokkeert een onbevestigde betaling een volgende aanvraag. */
    fun pending(): PendingCall = db.queryForObject("""
        select case
            when min(created_at) < now() - interval '10 minutes' then 'OVERDUE'
            when count(*) > 0 then 'BUSY'
            else 'NONE'
        end from ontology_call where status='BUSY'
    """) { row, _ -> PendingCall.valueOf(row.getString(1)) }!!

    fun reserve(queryId: String, request: Reservation): Long = db.queryForObject("""
        insert into ontology_call(query_id,position,model,request,reserved)
        values (?::uuid,?,?,?::jsonb,?) returning id
    """, Long::class.java, queryId, request.position, request.model.code, request.body, request.amount)!!

    fun recordResponse(id: Long, response: String, usage: Usage) {
        db.update("""
            update ontology_call set response=?::jsonb,duration_ms=?,tokens_in=?,tokens_out=?,cost=?,reserved=0 where id=?
        """, response, usage.durationMs, usage.input, usage.output, usage.cost, id)
    }

    fun fail(id: Long) {
        db.update("update ontology_call set status='FAILED' where id=?", id)
    }

    fun complete(id: Long) {
        db.update("update ontology_call set status='DONE' where id=?", id)
    }
}
