package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.ReviewRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Decision
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Job
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Proposal
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Verdicts
import nl.vdzon.hkh.zoekproeftuin.ontology.model.ArchiveType
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
internal class Review(
    private val repository: ReviewRepository, private val json: ObjectMapper, private val classification: Classification
) {
    fun changes() = repository.changes()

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
            val safe = validateType(type, decision, active, job.flatList)
            record(job.id,safe) { applyType(safe) }
        }
        // Na de typen, want een nieuw type kan zojuist zijn afgewezen.
        for (proposal in proposals.filter { it.alias!=null }) {
            val decision = aliasDecisions[proposal.type to proposal.alias]?.singleOrNull()
            val safe = validateAlias(proposal,decision)
            record(job.id,safe) { applyAlias(safe) }
        }
    }

    private fun validateType(
        type: ArchiveType, decision: Decision?, active: Map<Long, ArchiveType>, flatList: Boolean
    ): Decision {
        val manual = Decision(type.id,"REVIEW","Lokale controle nodig wegens ontbrekend, dubbel of ongeldig typebesluit")
        if (decision==null || decision.reason.isBlank()) return manual
        val target = active[decision.target]
        val valid = when(decision.action) {
            "MOVE" -> !flatList && type.kind=="E" && target?.kind=="E" && target.parent==null
            "MERGE" -> target?.kind==type.kind
            "RENAME" -> validLabel(decision.name) && repository.available(type.kind,requireNotNull(decision.name))
            "ACCEPT","ATTRIBUTE","REJECT","REVIEW" -> true
            else -> false
        }
        return if (valid) decision else manual
    }

    private fun validateAlias(proposal: Proposal, decision: Decision?): Decision {
        val manual = Decision(proposal.type,"CHECK","Lokale controle nodig voor zoekvariant",name=proposal.alias)
        if (decision==null || decision.reason.isBlank()) return manual
        if (decision.action!="ALIAS") return decision
        val type = classification.types().singleOrNull { it.id==proposal.type } ?: return manual
        val name = requireNotNull(proposal.alias)
        return if (validLabel(name) && repository.available(type.kind,name)) decision else manual
    }

    private fun record(call: Long, decision: Decision, change: () -> Unit) {
        val before = repository.snapshot(decision.id)
        change()
        repository.audit(call, decision, before)
    }

    private fun applyAlias(decision: Decision) {
        if (decision.action == "ALIAS") repository.addAlias(decision.id, requireNotNull(decision.name))
    }

    private fun applyType(decision: Decision) {
        val id = decision.id
        when (decision.action) {
            "MOVE" -> repository.move(id, requireNotNull(decision.target))
            "MERGE" -> repository.merge(id, requireNotNull(decision.target))
            "RENAME" -> repository.rename(id, requireNotNull(decision.name))
            "ACCEPT" -> repository.setStatus(id, "ACTIVE")
            "ATTRIBUTE" -> repository.setStatus(id, "ATTRIBUTE")
            "REJECT" -> repository.setStatus(id, "REJECTED")
            "REVIEW" -> repository.setStatus(id, "REVIEW")
            else -> error("Onbekend besluit")
        }
    }

    private val aliasActions = setOf("ALIAS","SKIP","CHECK")
}
