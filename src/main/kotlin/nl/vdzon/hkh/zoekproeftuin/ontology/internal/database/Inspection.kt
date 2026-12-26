package nl.vdzon.hkh.zoekproeftuin.ontology.internal.database

import tools.jackson.databind.JsonNode

/** Lokale leesweergaven voor de inspectiepagina. Details worden op aanvraag geladen. */
internal interface Inspection {
    /** Alle typen met tellingen in naamvolgorde. */
    fun types(): List<JsonNode>

    /** Ontwikkeling van de typenlijst per positie. */
    fun growth(): List<JsonNode>

    /** Afgekeurde treffers en reden per aanvraag. */
    fun invalid(): List<JsonNode>

    /** Beoordelingen met de nieuwste eerst. */
    fun decisions(): List<JsonNode>

    /** Aanvragen zonder berichtinhoud, nieuwste eerst. */
    fun calls(): List<JsonNode>

    /** Volledige lokale aanvraag en antwoord, leeg bij onbekende ID. */
    fun call(id: Long): List<JsonNode>

    /** Veldbewijs en modelcitaten inclusief brontitel voor dit type en samengevoegde typen. */
    fun evidence(id: Long): List<JsonNode>
}
