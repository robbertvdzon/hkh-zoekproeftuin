package nl.vdzon.hkh.zoekproeftuin.openrouter.model

/** Verbruik volgens de aanbieder, in tokens. Ontbrekend verbruik blijft onbekend. */
data class OpenRouterAnswer(val text: String, val inputTokens: Long?, val outputTokens: Long?)
