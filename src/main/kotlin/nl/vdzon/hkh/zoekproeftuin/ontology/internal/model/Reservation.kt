package nl.vdzon.hkh.zoekproeftuin.ontology.internal.model

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.Model

internal data class Reservation(val position: Int, val model: Model, val body: String) {
    val amount = model.reserve(body)
}
