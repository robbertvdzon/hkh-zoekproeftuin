package nl.vdzon.hkh.zoekproeftuin.ontology

/** Stand van één lokale proef. Aantallen zijn unieke bronnen, kosten in miljoensten USD.
 * Een reservering dekt een lopende of onbevestigde aanvraag. Er is geen betaalde start bij installatie.
 */
data class OntologyProgress(
    val state: String, val processed: Int, val planned: Int, val interval: Int,
    val budget: Long, val spent: Long, val reserved: Long, val tokensIn: Long, val tokensOut: Long,
    val elapsedMs: Long, val issue: String?,
)

/** Verwerkt uitsluitend de vooraf goedgekeurde wachtrij in volgorde, één aanvraag tegelijk. */
interface Ontology {
    /** Leest de actuele stand zonder een model aan te roepen. */
    fun progress(): OntologyProgress

    /** Pauzeert na de lopende aanvraag. Hervatten kan alleen met een goedgekeurde lijst,
     * budget en API-sleutel. Geeft false als de overgang niet mogelijk is.
     */
    fun setRunning(running: Boolean): Boolean
}
