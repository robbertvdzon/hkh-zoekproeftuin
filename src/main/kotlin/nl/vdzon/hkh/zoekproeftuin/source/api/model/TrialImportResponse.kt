package nl.vdzon.hkh.zoekproeftuin.source.api.model

internal data class TrialImportResponse(val total: Int, val changed: Int, val unchanged: Int)
internal data class DocumentImportResponse(val documentId: Long, val changed: Boolean)
