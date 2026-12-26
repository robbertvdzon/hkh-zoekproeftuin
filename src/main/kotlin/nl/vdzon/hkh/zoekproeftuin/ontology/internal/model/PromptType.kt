package nl.vdzon.hkh.zoekproeftuin.ontology.internal.model

import com.fasterxml.jackson.annotation.JsonInclude
import nl.vdzon.hkh.zoekproeftuin.ontology.model.ArchiveType

/** Alleen de betekenis en herkenning van een type zijn nodig voor de platte lijst. */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
internal data class PromptType(
    val id: Long, val kind: String, val name: String, val definition: String,
    val aliases: List<String>, val direction: String?, val inverse: List<String>, val status: String?
) {
    constructor(type: ArchiveType) : this(
        type.id, type.kind, type.name, type.definition, type.aliases,
        type.direction, type.inverse, type.status.takeIf { it == "NEW" }
    )
}
