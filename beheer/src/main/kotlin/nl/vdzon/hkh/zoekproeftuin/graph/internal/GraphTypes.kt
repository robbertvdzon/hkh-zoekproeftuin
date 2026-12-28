package nl.vdzon.hkh.zoekproeftuin.graph.internal

import nl.vdzon.hkh.zoekproeftuin.ontology.model.ArchiveType

/** Koppel uitsluitend eenduidige labels. Omgekeerde relaties vergen ook omkering
 * van de pijl en doen daarom niet mee. De oorspronkelijke tekst blijft bewaard. */
internal class GraphTypes(types: List<ArchiveType>) {
    private val byLabel = types.flatMap { type ->
        (type.aliases + type.name).map { label -> label.lowercase() to type.id }
    }.groupBy({ it.first }, { it.second })

    fun identify(labels: List<String>): Map<String, String> = buildMap {
        for (label in labels.distinct()) {
            val id = byLabel[label.lowercase()]?.distinct()?.singleOrNull() ?: continue
            put(label, id)
        }
    }
}
