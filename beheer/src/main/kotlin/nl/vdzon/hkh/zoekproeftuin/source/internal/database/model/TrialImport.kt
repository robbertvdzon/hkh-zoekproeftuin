package nl.vdzon.hkh.zoekproeftuin.source.internal.database.model

import nl.vdzon.hkh.zoekproeftuin.source.model.SourceVersion

/** Bij een geweigerde invoer blijft documentId naar de bestaande versie wijzen. */
internal data class TrialImport(val documentId: Long, val changed: Boolean, val skipped: Boolean = false)

/** Snapshot onder het recordslot. De vergelijking heeft de eerdere tekst zelf niet nodig. */
internal data class LatestDocument(
    val id: Long, val version: Int, val modified: String, val metadataHash: String,
    val ocrHash: String?, val hasOcr: Boolean
) {
    /** null betekent dat deze invoer een nieuwe versie vergt. Een intrekking moet
     * onmiddellijk ingaan, ook als het OCR-bestand tegelijk verdwijnt. */
    fun reuse(source: SourceVersion): TrialImport? {
        if (metadataHash == source.metadataSha256 && ocrHash == source.ocrSha256) return TrialImport(id, false)
        val older = source.fields[34].substringBefore('|') < modified.substringBefore('|')
        val missingOcr = hasOcr && source.ocr.isNullOrBlank()
        val publishable = source.fields[21].matches(Regex("[1-9][0-9]{3,4}"))
        if (older || (missingOcr && publishable)) return TrialImport(id, false, skipped = true)
        return null
    }
}
