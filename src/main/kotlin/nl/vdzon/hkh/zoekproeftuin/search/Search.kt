package nl.vdzon.hkh.zoekproeftuin.search

import nl.vdzon.hkh.zoekproeftuin.search.model.*

/** Vergelijk vier onafhankelijke ranglijsten en de gezamenlijke top 50 van actuele documenten. */
interface Search {
    /**
     * Eén tot 200 tekens, bijvoorbeeld 'VV20 kampioen'. Per route maximaal 50 unieke bronnen.
     * Een uitgevallen route krijgt een melding en telt niet mee. Nul treffers geeft een lege lijst.
     * Bij gelijke scores komt het laagste document-ID eerst. Er wordt niets opgeslagen.
     */
    fun search(query: SearchQuery): SearchResult
}
