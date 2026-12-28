package nl.vdzon.hkh.zoekproeftuin.source.internal

import nl.vdzon.hkh.zoekproeftuin.source.internal.database.TrialDocumentRepository
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.model.TrialImport
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service

@Service
@Profile("trial")
internal class TrialImporter(
    private val documents: TrialDocumentRepository,
    @Value("\${hkh.trial.sources:zcbs-proeftuin}") directory: String
) {
    private val files = ZcbsFiles(directory)
    private val log = LoggerFactory.getLogger(javaClass)

    /** Eén transactie per document. Een herhaling na uitval slaat ongewijzigde versies over. */
    @Synchronized
    fun importSelection(): List<TrialImport> = ExportLayout.entries.flatMap { layout ->
        val results = files.readSelection(layout).map(documents::store).toList()
        log.info("stap=proefimport collectie={} aantal={} gewijzigd={} overgeslagen={}",
            layout.collection, results.size, results.count { it.changed }, results.count { it.skipped })
        results
    }

    @Synchronized
    fun importOne(collection: String, number: String): TrialImport? {
        val layout = ExportLayout.entries.find { it.collection == collection } ?: return null
        if (!number.matches(Regex("[0-9]{1,32}"))) return null
        return files.read(layout, number)?.let(documents::store)
    }
}
