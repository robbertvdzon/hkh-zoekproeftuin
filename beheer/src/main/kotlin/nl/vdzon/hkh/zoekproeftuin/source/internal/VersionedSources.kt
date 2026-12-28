package nl.vdzon.hkh.zoekproeftuin.source.internal

import nl.vdzon.hkh.zoekproeftuin.source.ZcbsSources
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.VersionRepository
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceQuery
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceVersion
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceRecord
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
internal class VersionedSources(
    private val files: ZcbsFiles,
    private val versions: VersionRepository
) : ZcbsSources {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun importOne(collection: String, number: String): SourceVersion? {
        val layout = requireNotNull(ExportLayout.entries.find { it.collection == collection })
        require(number.matches(Regex("[0-9]{1,32}")))
        versions.lock(collection, number)
        val candidate = files.read(layout, number) ?: return null
        val previous = versions.latest(collection, number)
        val stored = saveIfChanged(previous, candidate)
        log.info("stap=bronversie collectie={} gewijzigd={} ocrTekens={}",
            collection, previous?.id != stored.id, stored.ocr?.length)
        return stored
    }

    private fun saveIfChanged(previous: SourceVersion?, candidate: SourceVersion): SourceVersion {
        if (previous == null) return versions.append(candidate)
        if (previous.metadataSha256 == candidate.metadataSha256 &&
            previous.ocrSha256 == candidate.ocrSha256) return previous
        check(previous.ocr.isNullOrBlank() || !candidate.ocr.isNullOrBlank()) {
            "Eerder aanwezige OCR ontbreekt"
        }
        check(candidate.fields[34].substringBefore('|') >= previous.fields[34].substringBefore('|')) {
            "Oudere metadata dan de laatste import"
        }
        return versions.append(candidate)
    }

    override fun publicArticle(version: SourceVersion): SourceRecord? {
        if (version.collection != "artikelen") return null
        val body = version.ocr?.takeIf { it.isNotBlank() } ?: return null
        if (publicText(version.collection, version.rawLine) == null) return null
        if (Regex("(?i)@|https?://|www[.]").containsMatchIn(body)) return null
        val fields = (5..8).associateWith { version.fields[it] } + (35 to body)
        return SourceRecord("artikelen/${version.number}", version.fields[5], body, fields)
    }

    override fun read(id: Long) = versions.read(id)
    override fun search(query: SourceQuery) = versions.search(query)
}
