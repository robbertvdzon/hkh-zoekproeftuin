package nl.vdzon.hkh.zoekproeftuin.extraction.internal.model

/** Bereik in UTF-16 binnen de oorspronkelijke OCR, einde exclusief. */
internal data class OcrPart(val start: Int, val end: Int)

/** Bewaar ook het originele modelantwoord bij een afgekeurd deel. */
internal data class PartAnswer(val part: OcrPart, val raw: String)
