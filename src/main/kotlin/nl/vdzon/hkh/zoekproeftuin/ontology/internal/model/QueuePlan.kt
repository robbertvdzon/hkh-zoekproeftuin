package nl.vdzon.hkh.zoekproeftuin.ontology.internal.model

internal data class QueuePlan(
    val sourceIds: List<String>,
    val interval: Int,
    val budget: Long,
    val separateFields: Boolean = false,
    val collectionRules: Boolean = false,
    val flatList: Boolean = false,
    val batchReview: Boolean = false
)
