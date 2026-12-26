package nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.ReviewRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Decision
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Proposal
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

/** Open voorstellen en de wijzigingen die na lokale validatie zijn toegestaan. */
@Repository
internal class JdbcReviewRepository(private val db: JdbcTemplate) : ReviewRepository {
    // Eén letterlijk voorbeeld per nieuw type of alias. De complete bewijslijst blijft lokaal.
    override fun changes() = db.query("""
        select distinct on (h.type_id,h.proposed_alias) h.type_id,h.proposed_alias,h.evidence
        from ontology.ontology_hit h join ontology.ontology_call c on c.id=h.call_id
        join ontology.ontology_type t on t.id=h.type_id
        where c.position>(select reviewed from ontology.ontology_run)
          and (t.status='NEW' or h.proposed_alias is not null)
        order by h.type_id,h.proposed_alias,h.id
    """) { r,_ -> Proposal(r.getLong(1),r.getString(2),r.getString(3)) }

    override fun available(kind: String,name: String) = db.queryForObject("""
        select not exists(select from ontology.ontology_type t where kind=? and
            (lower(name)=lower(?) or exists(select from unnest(t.aliases || t.reverse_terms) a where lower(a)=lower(?))))
    """,Boolean::class.java,kind,name,name)==true

    override fun snapshot(id: Long): String = db.queryForObject(
        "select to_jsonb(t)::text from ontology.ontology_type t where id=?", String::class.java, id
    )!!

    override fun addAlias(id: Long, name: String) {
        check(db.update("""
            update ontology.ontology_type set aliases=array_append(aliases,?::text) where id=? and status='ACTIVE'
        """, name, id) == 1)
    }

    override fun move(id: Long, parent: Long) {
        db.update("update ontology.ontology_type set parent=?, status='ACTIVE' where id=?", parent, id)
    }

    override fun merge(id: Long, target: Long) {
        db.update("update ontology.ontology_type set merged_into=?, status='MERGED' where id=?", target, id)
    }

    override fun rename(id: Long, name: String) {
        db.update("update ontology.ontology_type set name=?,status='ACTIVE' where id=?", name, id)
    }

    override fun setStatus(id: Long, status: String) {
        db.update("update ontology.ontology_type set status=? where id=?", status, id)
    }

    override fun audit(call: Long,decision: Decision,before: String) {
        db.update("""
            insert into ontology.ontology_change(call_id,type_id,action,reason,before_value,after_value)
            select ?,id,?,?,?::jsonb,to_jsonb(t) from ontology.ontology_type t where id=?
        """,call, decision.action, decision.reason, before, decision.id)
    }

}
