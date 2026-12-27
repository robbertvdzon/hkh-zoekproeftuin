package nl.vdzon.hkh.zoekproeftuin.article.internal.model

import nl.vdzon.hkh.zoekproeftuin.article.model.*

/** De volgorde van de documentversies bepaalt de bronnummers van beide antwoorden. */
internal data class Reading(
    val question: String, val topic: Topic, val plan: QuestionPlan,
    val ids: List<Long>, val facts: List<Fact>, val created: Long = System.nanoTime(),
    val paragraphs: List<Paragraph> = emptyList(),
    val pending: PendingAudit? = null
)

internal data class PendingAudit(
    val draft: List<Paragraph>, val facts: List<Fact>, val request: String?,
    val checked: Map<Int, Revision> = emptyMap(), val short: String? = null,
    val originals: Map<Int, Paragraph> = emptyMap()
)

internal data class EditPlan(val text: String, val image: String = "", val amount: Int = 2, val keyword: String = "")
