package nl.vdzon.hkh.zoekproeftuin.ontology.model

data class TypeQuery(
    val text: String = "",
    val kind: TypeKind? = null,
    val offset: Int = 0,
    val limit: Int = 20
) {
    init {
        require(offset >= 0 && limit in 1..100 && text.length <= 200)
    }
}
