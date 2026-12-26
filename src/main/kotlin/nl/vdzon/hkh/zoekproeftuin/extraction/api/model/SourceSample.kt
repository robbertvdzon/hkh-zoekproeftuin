package nl.vdzon.hkh.zoekproeftuin.extraction.api.model

import nl.vdzon.hkh.zoekproeftuin.extraction.model.Claim

/** Bewijsposities zijn nulgebaseerde UTF-16-offsets in veld 0–34 of in de OCR (35). */
internal data class SourceSample(
    val version: Long, val origin: String, val line: Int, val fields: Int,
    val ocrCharacters: Int?, val claims: List<Claim>,
    val analysis: String, val reading: nl.vdzon.hkh.zoekproeftuin.extraction.model.ArticleReading?
)
