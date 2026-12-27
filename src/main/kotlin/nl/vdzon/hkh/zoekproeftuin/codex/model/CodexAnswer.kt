package nl.vdzon.hkh.zoekproeftuin.codex.model

/** Verbruik volgens de aanbieder, in tokens. Ontbrekend verbruik blijft onbekend. */
data class CodexAnswer(val text: String, val inputTokens: Long?, val outputTokens: Long?, val cachedTokens: Long? = null)
