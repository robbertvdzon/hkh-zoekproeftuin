package nl.vdzon.hkh.zoekproeftuin.article.internal.model

import nl.vdzon.hkh.zoekproeftuin.article.model.*
import java.math.BigDecimal

internal data class Turn(val question: String, val replies: List<Fact>)
internal data class ModelReply(val parts: List<String>, val cost: BigDecimal?)
internal data class Findings(val facts: List<Fact>, val costs: List<BigDecimal?>, val documents: List<Long>)
internal data class Journal(val events: List<Update>)
