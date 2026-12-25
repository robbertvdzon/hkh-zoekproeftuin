package nl.vdzon.hkh.zoekproeftuin.ontology.internal.model

import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource

/** Alleen het volgnummer, de collectie en de vrije tekst verlaten de lokale applicatie. */
internal data class BatchSource(val position: Int, val source: PublicSource, val fields: List<FieldHit>) {
    fun publicInput() = SourceText(position, source.collection, source.text)
}

internal data class SourceText(val position: Int, val collection: String, val text: String)

internal data class BatchInput(
    val types: List<PromptType>,
    val instructions: Map<String, String>,
    val sources: List<SourceText>
)
