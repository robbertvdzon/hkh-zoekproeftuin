package nl.vdzon.hkh.zoekproeftuin.source.model

/** Een onveranderlijke bron met originele veldvolgorde. [line] telt vanaf 1.
 * [ocr] is null bij een ontbrekend bestand en leeg bij een leeg bestand.
 * De metadata-hash omvat kopregel, LF en rij. De OCR-hash geldt voor de bestandsbytes. */
data class SourceVersion(
    val id: Long,
    val collection: String,
    val number: String,
    val origin: String,
    val line: Int,
    val header: String,
    val rawLine: String,
    val metadataSha256: String,
    val ocr: String?,
    val ocrEncoding: String?,
    val ocrSha256: String?
) {
    val labels = header.split('\t')
    val fields = rawLine.split('\t')
}
