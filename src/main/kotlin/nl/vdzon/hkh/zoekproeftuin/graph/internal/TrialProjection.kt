package nl.vdzon.hkh.zoekproeftuin.graph.internal

import nl.vdzon.hkh.zoekproeftuin.extraction.model.GraphFact
import nl.vdzon.hkh.zoekproeftuin.graph.internal.database.model.ConnectionRow
import nl.vdzon.hkh.zoekproeftuin.graph.internal.database.model.LocalIdentity
import nl.vdzon.hkh.zoekproeftuin.graph.internal.database.model.FactRow

/** De volledige bewering, ook als zij één of juist veel deelnemers heeft, blijft bij extraction. */
internal class TrialProjection(private val facts: List<GraphFact>) {
    /** Een expliciete plaatsrelatie kan een locatie uit fotometadata tegenspreken. */
    fun statedPlaces(): Map<Long, Set<String>> = facts.asSequence()
        .filter { it.participantsComplete && it.typeId == "R027" && it.participants.size == 2 }
        .map { it.participants }
        .filter { it.last().typeId == "E365" }
        .groupBy({ it.first().entityId }, { it.last().name.trim().lowercase() })
        .mapValues { it.value.toSet() }

    fun identities(): List<LocalIdentity> = facts.flatMap { fact ->
        fact.participants.map {
            LocalIdentity(it.entityId, fact.documentId, fact.claimId, it.typeId, it.name)
        }
    }.sortedBy { it.claimId }.distinctBy { it.entityId }

    /** Bewaar alle andere beweringen per knoop zonder kunstmatige paren te maken. */
    fun standalone(assignments: Map<Long, Long>, links: List<ConnectionRow>): List<FactRow> {
        val linked = links.map { it.claimId }.toSet()
        return facts.filterNot { it.claimId in linked }.flatMap { fact ->
            fact.participants.map { assignments.getValue(it.entityId) }.distinct().map { node ->
                FactRow(fact.claimId, fact.documentId, fact.typeId, fact.description, node)
            }
        }
    }

    fun connections(assignments: Map<Long, Long>): List<ConnectionRow> = facts.mapNotNull { fact ->
        // Twee overgebleven deelnemers kunnen bijvoorbeeld een getuige en een locatie zijn.
        if (!fact.participantsComplete) return@mapNotNull null
        val pair = fact.participants.map { assignments.getValue(it.entityId) }
        // Zonder eenduidig paar zou een pijl een willekeurige rol suggereren.
        if (pair.size != 2 || pair.first() == pair.last()) return@mapNotNull null
        val directed = fact.typeId.startsWith("R") && fact.typeId !in symmetric
        val (from, to) = if (directed) pair else pair.sorted()
        ConnectionRow(fact.claimId, fact.documentId, fact.typeId, fact.description, from, to, directed)
    }

    private companion object {
        // Broer of zus, gehuwd, aangrenzend, verloofd.
        val symmetric = setOf("R006", "R012", "R018", "R036")
    }
}
