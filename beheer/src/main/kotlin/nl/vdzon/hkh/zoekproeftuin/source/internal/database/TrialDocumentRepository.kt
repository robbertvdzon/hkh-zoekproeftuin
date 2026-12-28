package nl.vdzon.hkh.zoekproeftuin.source.internal.database

import nl.vdzon.hkh.zoekproeftuin.source.internal.database.model.TrialImport
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceVersion
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument

internal interface TrialDocumentRepository : PublicDocumentRepository {
    fun imported(): Map<String, Long>

    /** Vergrendel de bronsleutel en voeg bij gewijzigde inhoud één versie toe.
     * Oudere metadata en verlies van eerder aanwezige OCR bij openbare bronnen
     * geven skipped=true. Het document-ID verwijst dan naar de behouden versie. */
    fun store(source: SourceVersion): TrialImport
}
