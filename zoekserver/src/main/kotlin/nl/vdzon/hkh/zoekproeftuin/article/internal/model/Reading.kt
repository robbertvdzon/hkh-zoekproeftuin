package nl.vdzon.hkh.zoekproeftuin.article.internal.model

import nl.vdzon.hkh.zoekproeftuin.article.model.*

/** De volgorde van de documentversies bepaalt de bronnummers van beide antwoorden. */
internal data class Reading(
    val question: String, val topic: Topic, val plan: QuestionPlan,
    val ids: List<Long>, val facts: List<Fact>, val created: Long = System.nanoTime(),
    val paragraphs: List<Paragraph> = emptyList()
)
