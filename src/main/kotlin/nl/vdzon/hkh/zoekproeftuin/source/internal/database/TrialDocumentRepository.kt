package nl.vdzon.hkh.zoekproeftuin.source.internal.database

import nl.vdzon.hkh.zoekproeftuin.source.internal.database.model.TrialImport
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceVersion
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument

internal interface TrialDocumentRepository : PublicDocumentRepository {
    fun imported(): Map<String, Long>

    /** Vergrendel de bronsleutel en voeg uitsluitend bij gewijzigde inhoud een versie toe. */
    fun store(source: SourceVersion): TrialImport
}
