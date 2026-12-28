package nl.vdzon.hkh.zoekproeftuin.openrouter.model

import java.math.BigDecimal

/** Verbruik volgens OpenRouter. Ontbrekende waarden blijven onbekend, ook bij gratis modellen. */
data class OpenRouterAnswer(
    val text: String,
    val inputTokens: Long?,
    val outputTokens: Long?,
    val costUsd: BigDecimal? = null
)
