package nl.vdzon.hkh.zoekproeftuin.ontology.internal.model

import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource

internal data class Job(
    val id: Long,
    val request: Reservation,
    val source: PublicSource?,
    val evidence: List<FieldHit> = emptyList()
) {
    val position = request.position
    val model = request.model
}
