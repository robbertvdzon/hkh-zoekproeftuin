package nl.vdzon.hkh.zoekproeftuin.ontology

import nl.vdzon.hkh.zoekproeftuin.ontology.model.*
import nl.vdzon.hkh.zoekproeftuin.ontology.model.ArchiveType

interface Types {
    /** Actieve en voorlopige typen met naam of alias die de tekst bevat, op ID.
     * Lege tekst vindt alles. Vanaf offset 0, maximaal 100, zonder score. */
    fun search(query: TypeQuery): List<ArchiveType>
}
