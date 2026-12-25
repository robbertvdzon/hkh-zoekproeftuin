package nl.vdzon.hkh.zoekproeftuin.ontology.api.model

import java.math.BigDecimal

/** Zonder replayIds loten we een nieuwe reeks. De veldkeuze is onafhankelijk van de volgorde. */
internal data class Plan(
    val budgetUsd: BigDecimal,
    val size: Int = 100,
    val interval: Int = 100,
    val replayIds: List<String>? = null,
    val separateFields: Boolean = false,
    val collectionRules: Boolean = false,
    val flatList: Boolean = false,
    val batchReview: Boolean = false
)
