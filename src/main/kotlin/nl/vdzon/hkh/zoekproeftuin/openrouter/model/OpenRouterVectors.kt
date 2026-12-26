package nl.vdzon.hkh.zoekproeftuin.openrouter.model

import java.math.BigDecimal

/** Eén vector per invoertekst, in invoervolgorde. Onbekend verbruik blijft leeg. */
data class OpenRouterVectors(
    val vectors: List<List<Double>>,
    val inputTokens: Long?,
    val costUsd: BigDecimal?
)
