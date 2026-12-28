package nl.vdzon.hkh.zoekproeftuin.ingestion.internal

import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model.Batch
import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model.Progress

/** Plan één groep na de onafhankelijke broncontrole. Een lege selectie omvat het hele archief.
 * room is de kleinste resterende ruimte boven de reserve, in procentpunten. */
internal object ArchivePlan {
    private const val GROUP_SIZE = 100
    private const val MAX_FAILURES = 10

    fun next(progress: Progress, selection: List<String>, readers: Int, room: Int, retried: Boolean): Batch {
        require(readers == 7 || readers == 14)
        require(selection.all { it in progress.collections })
        if (room <= 0) return Batch(stop = "abonnementsreserve")
        if (progress.state == "RUNNING") return Batch(stop = "groep loopt al")
        if (progress.failed > MAX_FAILURES) return Batch(stop = "te veel ongeldige lezingen")

        val collection = selection.firstOrNull { name ->
            val counts = progress.collections.getValue(name)
            counts.pending() > 0
        }
        val selected = selection.ifEmpty { progress.collections.keys.toList() }
        val review = selected.sumOf { progress.collections.getValue(it).review }
        if (selection.isNotEmpty() && collection == null) return finished(review)
        val remaining = if (collection == null) progress.total - progress.processed - review
            else progress.collections.getValue(collection).pending()
        if (remaining <= 0) return finished(review)

        val issue = progress.issue
        if (issue == "Codex heeft geen antwoord gegeven" && !retried) {
            return Batch(1, collection, retry = true)
        }
        if (issue != null && !issue.startsWith("Ongeldige")) return Batch(stop = "controleer de lezing of login")
        val maximum = if (room == 1) readers else GROUP_SIZE
        return Batch(minOf(maximum, remaining), collection)
    }

    private fun finished(review: Int) =
        Batch(stop = if (review > 0) "handmatige controle nodig" else "selectie klaar")
}
