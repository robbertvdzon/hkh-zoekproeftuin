package nl.vdzon.hkh.zoekproeftuin.source.internal.database

import nl.vdzon.hkh.zoekproeftuin.source.LocationIndex
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument

/** Alleen vrijgegeven velden. De laatste versie per nummer bepaalt de zoekresultaten. */
interface PublicDocumentRepository : LocationIndex {
    fun current(collection: String): List<Long>
    /** Lees op ID, uitsluitend als de versie nog actueel en openbaar is. */
    fun findCurrent(id: Long): TrialDocument?

    /** Lees de nog actuele openbare documenten in één keer. Onbekende IDs vallen weg. */
    fun currentById(ids: Collection<Long>): Map<Long,TrialDocument> =
        ids.mapNotNull(::findCurrent).associateBy { it.id }

    /** Lees een openbare versie als ook de nieuwste versie openbaar is. */
    fun find(id: Long): TrialDocument?
    fun search(query: String, offset: Int = 0): List<TrialDocument>

    /** Zoek op exacte titel of op volledige naam in een bidprentje, zonder onderscheid
     * tussen hoofdletters en kleine letters. Bij partnernaam zoeken via de echtgenoot.
     * Maximaal twee actuele openbare documenten op ID. Twee betekent dubbelzinnig. */
    fun subjects(name: String, person: Boolean, viaPartner: Boolean): List<TrialDocument>
}
