package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.ArchiveType
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.FieldHit
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Hit

/** Typen en het bijbehorende bewijs per archiefbron. */
internal interface TypeRepository {
    /** Lees actieve en voorlopige typen op ID, met aantallen unieke bronnen. */
    fun types(): List<ArchiveType>

    /** Bewaar kolom en waarde als bewijs voor bestaande starttypen. */
    fun saveFields(sourceId: String, hits: List<FieldHit>)

    /** Bewaar de reden van afwijzing voor een treffer, genummerd vanaf 1. */
    fun invalid(callId: Long, item: Int, reason: String)

    /** Bewaar één modeltreffer met citaat en leesrichting. Identieke treffers tellen één keer. */
    fun saveEvidence(callId: Long, sourceId: String, typeId: Long, hit: Hit)

    /** Zoek een voorlopig of samengevoegd type. Geef null bij een nieuwe naam en weiger eerder afgewezen namen. */
    fun existingId(kind: String, name: String): Long?

    /** Maak een voorlopig type en geef de nieuwe ID terug. */
    fun propose(call: Long, hit: Hit): Long
}
