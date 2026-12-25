package nl.vdzon.hkh.zoekproeftuin.extraction.internal

import nl.vdzon.hkh.zoekproeftuin.extraction.ClaimExtractor
import nl.vdzon.hkh.zoekproeftuin.source.Archive
import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.nio.file.Path

/** Alleen via het importprofiel. Eén transactie houdt bronversies en bewijs bij elkaar. */
@Component
@Profile("import")
internal class ImportCommand(
    private val archive: Archive,
    private val extractor: ClaimExtractor,
    private val cache: CachedAnalyses,
    private val store: ClaimStore,
) : ApplicationRunner {
    @Transactional
    override fun run(args: ApplicationArguments) {
        val directory = Path.of(requireNotNull(args.getOptionValues("archive")) { "Gebruik --archive=map" }.single())
        val records = archive.importDirectory(directory)
        for (record in records) {
            val claims = extractor.extractDates(record)
            if (claims.isNotEmpty()) store.save(record.id, "bidprent", "datum-1", "{}", claims)
        }
        args.getOptionValues("analyses")?.single()?.let {
            cache.importFile(Path.of(it), records.associateBy { record -> record.id })
        }
        LoggerFactory.getLogger(javaClass).info("stap=extractie beschreven={}", records.size)
    }
}
