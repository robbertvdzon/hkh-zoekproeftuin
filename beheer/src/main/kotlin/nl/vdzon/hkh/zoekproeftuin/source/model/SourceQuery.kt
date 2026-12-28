package nl.vdzon.hkh.zoekproeftuin.source.model

data class SourceQuery(val text: String, val collection: String = "", val offset: Int = 0, val limit: Int = 20)
data class SourceHit(val id: String, val title: String)
data class SourceContext(val line: Int, val labels: List<String>, val fields: Map<Int, String>, val text: String)
