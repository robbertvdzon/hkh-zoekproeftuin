package nl.vdzon.hkh.zoekproeftuin.extraction.internal

import java.nio.file.Path
import nl.vdzon.hkh.zoekproeftuin.extraction.ClaimExtractor
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ClaimStore
import nl.vdzon.hkh.zoekproeftuin.source.Archive
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** Eén transactie houdt bronversies en bewijs bij elkaar. */
@Component
internal class ImportCommand(
    private val archive: Archive,
    private val extractor: ClaimExtractor,
    private val cache: CachedAnalyses,
    private val store: ClaimStore,
) {
    @Transactional
    fun importArchive(directory: Path,analyses: Path?): Int {
        val records = archive.importDirectory(directory)
        for (record in records) {
            val claims = extractor.extractDates(record)
            if (claims.isNotEmpty()) store.save(record.id, "bidprent", "datum-1", "{}", claims)
        }
        analyses?.let {
            cache.importFile(it, records.associateBy { record -> record.id })
        }
        LoggerFactory.getLogger(javaClass).info("stap=extractie beschreven={}", records.size)
        return records.size
    }
}
