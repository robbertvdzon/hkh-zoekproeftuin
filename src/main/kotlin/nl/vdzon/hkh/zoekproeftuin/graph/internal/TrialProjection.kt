package nl.vdzon.hkh.zoekproeftuin.graph.internal

import nl.vdzon.hkh.zoekproeftuin.extraction.model.GraphFact
import nl.vdzon.hkh.zoekproeftuin.graph.internal.database.model.ConnectionRow
import nl.vdzon.hkh.zoekproeftuin.graph.internal.database.model.LocalIdentity

/** De volledige bewering, ook als zij één of juist veel deelnemers heeft, blijft bij extraction. */
internal class TrialProjection(private val facts: List<GraphFact>) {
    fun identities(): List<LocalIdentity> = facts.flatMap { fact ->
        fact.participants.map {
            LocalIdentity(it.entityId, fact.documentId, fact.claimId, it.typeId, it.name)
        }
    }.sortedBy { it.claimId }.distinctBy { it.entityId }

    fun connections(assignments: Map<Long, Long>): List<ConnectionRow> = facts.mapNotNull { fact ->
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
