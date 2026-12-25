package nl.vdzon.hkh.zoekproeftuin.ontology.internal.model

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.validLabel

internal data class Hit(
    val id: Long?, val term: String, val quote: String, val alias: String? = null,
    val name: String? = null, val parent: Long? = null, val definition: String? = null,
    val kind: String, val direction: String? = null, val reversed: Boolean = false
) {
    fun verify(text: String) {
        require(kind in setOf("E","G","R")) { "categorie" }
        require(term.isNotBlank() && term.length<=100 && term in quote) { "term" }
        require(quote.length<=400 && '\n' !in quote && quote in text) { "citaat" }
        require(alias==null || (!reversed && alias==term && validLabel(alias))) { "alias" }
        require(!reversed || kind=="R") { "richting" }
        if (id!=null) {
            require(name==null && parent==null && definition==null && direction==null) { "bestaand" }
            return
        }
        require(validLabel(name) && !definition.isNullOrBlank() && definition.length<=240) { "type" }
        require(kind=="E" || parent==null) { "niveau" }
        if (kind=="R") {
            require(direction!=null && direction.split('→','↔').let { parts ->
                parts.size==2 && parts.all { validLabel(it.trim()) }
            }) { "richting" }
        } else require(direction==null) { "richting" }
    }
}
