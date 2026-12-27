package nl.vdzon.hkh.zoekproeftuin.search

import nl.vdzon.hkh.zoekproeftuin.search.model.*

/** Vergelijk vier onafhankelijke ranglijsten en de gezamenlijke top 50 van actuele documenten. */
interface Search {
    /**
     * Eén tot 200 tekens, bijvoorbeeld 'VV20 kampioen'. Per route maximaal 50 unieke bronnen.
     * Een uitgevallen route krijgt een melding en telt niet mee. Nul treffers geeft een lege lijst.
     * Gewogen Reciprocal Rank Fusion vanaf positie 1. Bij minstens twee exacte woorden geeft de woordroute 3 / (2 + positie).
     * Anders geeft elke route gewicht / (5 + positie).
     * Vector heeft gewicht 1,5, de overige routes 1. Een eerste vectorpositie geeft dus 0,25 punt.
     * De score geeft de rangorde aan en is geen kans dat het document de vraag beantwoordt.
     * selectedIds bevat de selectie uit de gecombineerde top tien in dezelfde volgorde.
     * Leeg betekent geen sterke aanwijzing. Bij storing is de selectie null en blijven de routes beschikbaar.
     * Bij gelijke scores komt het laagste document-ID eerst. Er wordt niets opgeslagen.
     */
    fun search(query: SearchQuery): SearchResult
}
