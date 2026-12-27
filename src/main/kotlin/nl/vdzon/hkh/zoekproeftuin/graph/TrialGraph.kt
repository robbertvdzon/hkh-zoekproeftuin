package nl.vdzon.hkh.zoekproeftuin.graph

import nl.vdzon.hkh.zoekproeftuin.graph.model.*

/** Voorlopige verbanden uit de gekozen lezingen. Controleer een antwoord altijd in de bron. */
interface TrialGraph {
    /** Vervang de projectie atomair. Eerdere beoordelingen blijven bewaard. Geen modelaanroep. */
    fun rebuild(): GraphBuild

    /** Bereken een alternatieve projectie in het geheugen. Bewaar bestaande koppelingen en wijzig geen tabel. */
    fun preview(relationsOnly: Boolean): List<GraphEvidence>

    /**
     * Zoek in namen zonder onderscheid in hoofdletters, spaties en leestekens.
     * 'ado20' vindt ook 'ADO ’20'. Exacte namen eerst, daarna op naam en ID.
     * Zonder letterlijke treffer vanaf zes tekens ook vergelijkbare namen (trigram vanaf 0,6).
     * Die suggesties hebben approximate=true en zijn geen identiteitsbeslissing.
     * Een lege vraag toont alle actieve knopen. Offset vanaf 0, limiet 1–100, leeg bij geen resultaat.
     */
    fun search(query: GraphQuery): List<GraphNode>

    /** Maximaal 50 andere documenten met gedeelde of voorgestelde knopen. Bevestigde eerst. */
    fun related(documentId: Long): List<RelatedSource>

    /** Alle directe verbindingen bij dezelfde zoeknaam en hetzelfde type, ook buiten de zoekpagina. */
    fun group(nodeId: Long): GraphGroup?

    /** Toon één stap in beide richtingen met bijbehorende bronnen. Null bij een onbekende of inactieve knoop. */
    fun explore(nodeId: Long): GraphView?

    /**
     * Bevestig of verwerp een actuele kandidaat met motivering en herbouw de verbindingen.
     * Geeft null als de kandidaat intussen vervallen is. Ongeldige invoer geeft IllegalArgumentException.
     */
    fun decide(matchId: Long, decision: GraphDecision): GraphBuild?
}
