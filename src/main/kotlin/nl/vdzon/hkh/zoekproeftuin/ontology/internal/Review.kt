package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

internal data class Verdicts(val decisions: List<Decision>)
internal data class Decision(
    val id: Long, val action: String, val reason: String, val target: Long? = null, val name: String? = null
)
internal data class Proposal(val type: Long, val alias: String?, val evidence: String)

@Component
internal class Review(
    private val db: JdbcTemplate, private val json: ObjectMapper, private val classification: Classification
) {
    // Eén letterlijk voorbeeld per nieuw type of alias. De complete bewijslijst blijft lokaal.
    fun changes() = db.query("""
        select distinct on (h.type_id,h.proposed_alias) h.type_id,h.proposed_alias,h.evidence
        from ontology_hit h join ontology_call c on c.id=h.call_id
        join ontology_type t on t.id=h.type_id
        where c.position>(select reviewed from ontology_run)
          and (t.status='NEW' or h.proposed_alias is not null)
        order by h.type_id,h.proposed_alias,h.id
    """) { r,_ -> Proposal(r.getLong(1),r.getString(2),r.getString(3)) }

    fun apply(job: Job, content: String) {
        val decisions = json.readValue(content,Verdicts::class.java).decisions
        val known = classification.types()
        val pending = known.filter { it.status=="NEW" }.map { it.id }.toMutableSet()
        val aliases = changes().filter { it.alias!=null }.map { it.type to it.alias }.toMutableSet()
        val active = known.filter { it.status=="ACTIVE" }.associateBy { it.id }
        for (d in decisions.sortedBy { it.action in aliasActions }) {
            require(d.reason.isNotBlank())
            val before = db.queryForObject("select to_jsonb(t)::text from ontology_type t where id=?",String::class.java,d.id)!!
            if (d.action in aliasActions) {
                require(aliases.remove(d.id to d.name))
                applyAlias(d)
            } else {
                require(pending.remove(d.id))
                applyType(d,active)
            }
            audit(job.id,d,before)
        }
        require(pending.isEmpty() && aliases.isEmpty())
        db.update("update ontology_run set reviewed=?",job.position)
    }

    private fun applyAlias(d: Decision) {
        if (d.action!="ALIAS") return
        val name = requireNotNull(d.name)
        require(validLabel(name) && classification.types().owner(name)==null)
        check(db.update("""
            update ontology_type set aliases=array_append(aliases,?::text) where id=? and status='ACTIVE'
        """,name,d.id)==1)
    }

    private fun applyType(d: Decision, active: Map<Long, EntityType>) {
        when (d.action) {
            "MOVE","MERGE" -> {
                val target = requireNotNull(active[d.target])
                if (d.action=="MOVE") require(target.parent==null)
                val sql = if (d.action=="MOVE") "parent=?, status='ACTIVE'" else "merged_into=?, status='MERGED'"
                db.update("update ontology_type set $sql where id=?",d.target,d.id)
            }
            "RENAME" -> {
                require(validLabel(d.name) && classification.types().owner(d.name!!)==null)
                db.update("update ontology_type set name=?,status='ACTIVE' where id=?",d.name,d.id)
            }
            else -> {
                val status = when (d.action) {
                    "ACCEPT" -> "ACTIVE"
                    "ATTRIBUTE" -> "ATTRIBUTE"
                    "REJECT" -> "REJECTED"
                    "REVIEW" -> "REVIEW"
                    else -> error("Onbekend besluit")
                }
                db.update("update ontology_type set status=? where id=?",status,d.id)
            }
        }
    }

    private fun audit(call: Long,d: Decision,before: String) {
        db.update("""
            insert into ontology_change(call_id,type_id,action,reason,before_value,after_value)
            select ?,id,?,?,?::jsonb,to_jsonb(t) from ontology_type t where id=?
        """,call,d.action,d.reason,before,d.id)
    }

    private val aliasActions = setOf("ALIAS","SKIP","CHECK")
}
