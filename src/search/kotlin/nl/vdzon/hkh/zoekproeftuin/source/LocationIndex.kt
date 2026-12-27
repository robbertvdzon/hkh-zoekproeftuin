package nl.vdzon.hkh.zoekproeftuin.source

import nl.vdzon.hkh.zoekproeftuin.source.model.LocationFields

/** Alleen de locatievelden van actuele, openbare documenten. Geen OCR of beheerdata. */
fun interface LocationIndex {
    /** Eén rij per document-ID, geen volgorde. Ontbrekende velden zijn null. */
    fun locations(): Map<Long, LocationFields>
}
