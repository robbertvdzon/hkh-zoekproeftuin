package nl.vdzon.hkh.zoekproeftuin.ontology.internal.model

import nl.vdzon.hkh.zoekproeftuin.ontology.model.OntologyProgress

/** De wachtrij begint bij positie 1. Na de laatste bron volgt nog één controle. */
internal data class Run(
    val progress: OntologyProgress,
    val reviewed: Int,
    val separateFields: Boolean = false,
    val collectionRules: Boolean = false,
    val flatList: Boolean = false,
    val batchReview: Boolean = false
) {
    val processed = progress.processed
    val nextPosition = processed + 1
    val allSourcesRead = processed == progress.planned
    val reviewDue = processed > reviewed && (allSourcesRead || processed % progress.interval == 0)

    /** Alle bedragen zijn miljoensten van een dollar, inclusief open reserveringen. */
    fun canReserve(amount: Long) = amount <= progress.budget - progress.spent - progress.reserved
}
