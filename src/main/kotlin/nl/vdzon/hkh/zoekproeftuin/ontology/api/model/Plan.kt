package nl.vdzon.hkh.zoekproeftuin.ontology.api.model

import java.math.BigDecimal

internal data class Plan(val budgetUsd: BigDecimal, val size: Int = 100, val interval: Int = 100, val replayIds: List<String>? = null)
