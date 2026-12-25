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

    /** Voer uitsluitend eenduidige besluiten uit. Een ontbrekend, dubbel of ongeldig
     * antwoord blijft zichtbaar voor handmatige controle, zonder extra modelaanroep.
     */
    fun apply(job: Job, content: String) {
        val decisions = json.readValue(content,Verdicts::class.java).decisions
        val known = classification.types()
        val proposals = changes()
        val typeActions = decisions.filterNot { it.action in aliasActions }.groupBy { it.id }
        val aliasDecisions = decisions.filter { it.action in aliasActions }.groupBy { it.id to it.name }
        val active = known.filter { it.status=="ACTIVE" }.associateBy { it.id }
        for (type in known.filter { it.status=="NEW" }) {
            val decision = typeActions[type.id]?.singleOrNull()
            val safe = validateType(type,decision,active)
            record(job.id,safe) { applyType(safe,active) }
        }
        // Na de typen, want een nieuw type kan zojuist zijn afgewezen.
        for (proposal in proposals.filter { it.alias!=null }) {
            val decision = aliasDecisions[proposal.type to proposal.alias]?.singleOrNull()
            val safe = validateAlias(proposal,decision)
            record(job.id,safe) { applyAlias(safe) }
        }
        db.update("update ontology_run set reviewed=?",job.position)
    }

    private fun validateType(type: ArchiveType, decision: Decision?, active: Map<Long, ArchiveType>): Decision {
        val manual = Decision(type.id,"REVIEW","Lokale controle nodig wegens ontbrekend, dubbel of ongeldig typebesluit")
        if (decision==null || decision.reason.isBlank()) return manual
        val target = active[decision.target]
        val valid = when(decision.action) {
            "MOVE" -> type.kind=="E" && target?.kind=="E" && target.parent==null
            "MERGE" -> target?.kind==type.kind
            "RENAME" -> validLabel(decision.name) && available(type.kind,requireNotNull(decision.name))
            "ACCEPT","ATTRIBUTE","REJECT","REVIEW" -> true
            else -> false
        }
        return if (valid) decision else manual
    }

    private fun available(kind: String,name: String) = db.queryForObject("""
        select not exists(select from ontology_type t where kind=? and
            (lower(name)=lower(?) or exists(select from unnest(t.aliases || t.reverse_terms) a where lower(a)=lower(?))))
    """,Boolean::class.java,kind,name,name)==true

    private fun validateAlias(proposal: Proposal, decision: Decision?): Decision {
        val manual = Decision(proposal.type,"CHECK","Lokale controle nodig voor zoekvariant",name=proposal.alias)
        if (decision==null || decision.reason.isBlank()) return manual
        if (decision.action!="ALIAS") return decision
        val type = classification.types().singleOrNull { it.id==proposal.type } ?: return manual
        val name = requireNotNull(proposal.alias)
        return if (validLabel(name) && available(type.kind,name)) decision else manual
    }

    private fun record(call: Long, decision: Decision, change: () -> Unit) {
        val before = db.queryForObject("select to_jsonb(t)::text from ontology_type t where id=?",
            String::class.java,decision.id)!!
        change()
        audit(call,decision,before)
    }

    private fun applyAlias(d: Decision) {
        if (d.action!="ALIAS") return
        val name = requireNotNull(d.name)
        check(db.update("""
            update ontology_type set aliases=array_append(aliases,?::text) where id=? and status='ACTIVE'
        """,name,d.id)==1)
    }

    private fun applyType(d: Decision, active: Map<Long, ArchiveType>) {
        when (d.action) {
            "MOVE","MERGE" -> {
                val target = requireNotNull(active[d.target])
                if (d.action=="MOVE") require(target.kind=="E" && target.parent==null)
                val sql = if (d.action=="MOVE") "parent=?, status='ACTIVE'" else "merged_into=?, status='MERGED'"
                db.update("update ontology_type set $sql where id=?",d.target,d.id)
            }
            "RENAME" -> {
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
