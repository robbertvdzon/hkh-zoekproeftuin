package nl.vdzon.hkh.zoekproeftuin.ontology

import nl.vdzon.hkh.zoekproeftuin.ontology.model.OntologyProgress

/** Verwerkt uitsluitend de vooraf goedgekeurde wachtrij in volgorde, één aanvraag tegelijk. */
interface Ontology {
    /** Leest de actuele stand zonder een model aan te roepen. */
    fun progress(): OntologyProgress

    /** Pauzeert na de lopende aanvraag. Hervatten kan alleen met een goedgekeurde lijst,
     * budget en API-sleutel. Geeft false als de overgang niet mogelijk is.
     */
    fun setRunning(running: Boolean): Boolean
}
