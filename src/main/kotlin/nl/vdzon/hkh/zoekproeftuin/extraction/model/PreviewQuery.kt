package nl.vdzon.hkh.zoekproeftuin.extraction.model

/** Kies exact één aanbieder. De modelnaam hoort bij die aanbieder. */
data class PreviewQuery(val sourceId: String, val model: String, val route: Route)
enum class Route { CODEX, OPENAI, OPENROUTER }
data class Preview(val claims: List<Claim>, val inputTokens: Long?, val outputTokens: Long?)
