package nl.vdzon.hkh.zoekproeftuin.ontology.internal.database

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Decision
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Proposal

/** Voorstellen en wijzigingen die de lokale controle hebben doorstaan. */
internal interface ReviewRepository {
    /** Lees één bewijsfragment per nieuw type of nieuwe zoekvariant sinds de vorige controle. */
    fun changes(): List<Proposal>

    /** Controleer of de naam vrij is binnen deze categorie, inclusief zoekvarianten. */
    fun available(kind: String, name: String): Boolean

    /** Lees de toestand van één type als JSON voor het wijzigingslog. */
    fun snapshot(id: Long): String

    /** Voeg een zoekvariant toe aan een actief type. */
    fun addAlias(id: Long, name: String)

    /** Verplaats een type naar een andere hoofdgroep en activeer het. */
    fun move(id: Long, parent: Long)

    /** Laat de tellingen naar het doeltype verwijzen. Bewaar het oorspronkelijke bewijs. */
    fun merge(id: Long, target: Long)

    /** Wijzig de naam en activeer het type. */
    fun rename(id: Long, name: String)

    /** Bewaar de uitkomst van de beoordeling. */
    fun setStatus(id: Long, status: String)

    /** Bewaar het besluit met de toestand vóór en na de wijziging. */
    fun audit(call: Long, decision: Decision, before: String)
}
