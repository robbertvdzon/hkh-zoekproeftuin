package nl.vdzon.hkh.zoekproeftuin.extraction.internal

import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.Proposal
import nl.vdzon.hkh.zoekproeftuin.extraction.model.Claim

/** De volledige woordenlijst is vast gedurende een applicatieversie. */
internal class PreviewTypes(ontology: Ontology) {
    private val types = ontology.entityTypes() + ontology.eventTypes() + ontology.relationTypes()
    private val known = types.map { it.id }.toSet()

    fun instructions(): String {
        val rules = javaClass.getResource("/prompts/preview-types.txt")!!.readText()
        return rules + types.joinToString("\n") { type ->
            val names = (listOf(type.name) + type.aliases).joinToString(" | ")
            listOfNotNull(type.id, names, type.direction).joinToString(" ")
        }
    }

    fun classify(claim: Claim, fact: Proposal) = claim.copy(
        subjectType = checked(fact.subjectType, "E"),
        predicateType = checked(fact.predicateType, "GR"),
        objectType = checked(fact.objectType, "E")
    )

    private fun checked(id: String?, kinds: String): String? {
        if (id == null) return null
        require(id in known && id.first() in kinds) { "Onbekende of verkeerde typesleutel" }
        return id
    }
}
