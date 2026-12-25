package nl.vdzon.hkh.zoekproeftuin.ontology.model

/** Stand van één lokale proef. Aantallen zijn unieke bronnen, kosten in miljoensten USD.
 * Een reservering dekt een lopende of onbevestigde aanvraag. Er is geen betaalde start bij installatie.
 */
data class OntologyProgress(
    val state: String, val processed: Int, val planned: Int, val interval: Int,
    val budget: Long, val spent: Long, val reserved: Long, val tokensIn: Long, val tokensOut: Long,
    val elapsedMs: Long, val issue: String?,
)
