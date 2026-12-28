package nl.vdzon.hkh.zoekproeftuin.source.api.model

internal data class TrialImportResponse(val total: Int, val changed: Int, val unchanged: Int, val skipped: Int)
internal data class DocumentImportResponse(val documentId: Long, val changed: Boolean)
