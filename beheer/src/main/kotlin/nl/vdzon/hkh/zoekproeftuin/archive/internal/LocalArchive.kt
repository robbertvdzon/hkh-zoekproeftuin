package nl.vdzon.hkh.zoekproeftuin.archive.internal

import nl.vdzon.hkh.zoekproeftuin.archive.FactArchive
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.ArchiveRepository
import nl.vdzon.hkh.zoekproeftuin.archive.model.*
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

@Service
internal class LocalArchive(
    private val reader: ArchiveRepository,
    private val importer: ArchiveImporter
) : FactArchive {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun sync(): SyncResult {
        val (available, changed) = importer.synchronize()
        return SyncResult(available, changed, inventory())
    }

    override fun inventory() = reader.inventory()
    override fun document(id: String) = reader.document(id)
    override fun evidence(document: String, owner: String) = reader.evidence(document, owner)
    override fun vertices(document: String) = reader.vertices(document)
    override fun edges(document: String) = reader.edges(document)

    override fun search(query: Search) = reader.search(query).also {
        log.info("stap=feiten resultaten={} vanaf={}", it.size, query.offset)
    }

    override fun nodes(query: Search) = reader.nodes(query).also {
        log.info("stap=startknopen resultaten={} vanaf={}", it.size, query.offset)
    }
}
