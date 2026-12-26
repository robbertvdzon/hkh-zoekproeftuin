package nl.vdzon.hkh.zoekproeftuin.ontology.internal.database

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.PendingCall
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Reservation
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Usage

/** Betaalde modelaanvragen. Alle bedragen zijn microdollars. */
internal interface CallRepository {
    /** Controleer of een aanvraag loopt of langer dan tien minuten onbevestigd is. */
    fun pending(): PendingCall

    /** Reserveer de maximale kosten vóór verzending en geef de lokale aanvraag-ID terug. */
    fun reserve(queryId: String, request: Reservation): Long

    /** Bewaar het antwoord en vervang de reservering door het gemeten verbruik. */
    fun recordResponse(id: Long, response: String, usage: Usage)

    /** Markeer de aanvraag als mislukt. Een onbevestigde reservering blijft staan. */
    fun fail(id: Long)

    /** Bevestig de aanvraag na verwerking van het antwoord. */
    fun complete(id: Long)
}
