package nl.vdzon.hkh.zoekproeftuin.archive.internal

import nl.vdzon.hkh.zoekproeftuin.archive.DocumentIndex
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.DocumentRepository
import nl.vdzon.hkh.zoekproeftuin.archive.model.Search
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

@Service
internal class LocalDocumentIndex(private val repository: DocumentRepository) : DocumentIndex {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun documents(query: Search) = repository.documents(query).also {
        log.info("stap=bronnen vanaf={} aantal={}", query.offset, it.size)
    }

    override fun facts(document: String) = repository.facts(document).also {
        log.info("stap=bronfeiten aantal={}", it.size)
    }

    override fun related(document: String, offset: Int, limit: Int) =
        repository.related(document, offset, limit).also {
            log.info("stap=gedeelde_knopen vanaf={} aantal={}", offset, it.size)
        }
}
