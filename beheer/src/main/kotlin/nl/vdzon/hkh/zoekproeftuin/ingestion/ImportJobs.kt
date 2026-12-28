package nl.vdzon.hkh.zoekproeftuin.ingestion

/** Alleen de lokale importwachtrij. */
interface ImportJobs {
    /** Status van één documentversie, null als die nog nooit is ingepland. */
    fun search(documentId: Long): String?
}
