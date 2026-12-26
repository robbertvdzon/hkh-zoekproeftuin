package nl.vdzon.hkh.zoekproeftuin.ontology.model

/** E = entiteit, G = gebeurtenis, R = relatie. De letter is deel van de blijvende sleutel. */
enum class TypeKind { E, G, R }

/** [sourceCount] telt unieke bronnen bij de inventarisatie, geen actuele graphknopen.
 * [definition] en [direction] zijn alleen gevuld als ze bekend zijn.
 * [inverse] wisselt onderwerp en object en is dus geen gewoon synoniem. */
data class ArchiveType(
    val id: String,
    val kind: TypeKind,
    val name: String,
    val aliases: List<String>,
    val definition: String?,
    val direction: String?,
    val inverse: List<String>,
    val trial: Int,
    val sourceCount: Int
)
