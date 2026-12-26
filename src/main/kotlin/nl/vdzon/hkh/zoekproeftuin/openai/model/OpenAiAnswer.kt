package nl.vdzon.hkh.zoekproeftuin.openai.model

/** Verbruik volgens de aanbieder, in tokens. Ontbrekend verbruik blijft onbekend. */
data class OpenAiAnswer(val text: String, val inputTokens: Long?, val outputTokens: Long?)
