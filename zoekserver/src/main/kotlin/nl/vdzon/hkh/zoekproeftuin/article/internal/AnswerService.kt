package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.ArchiveAnswer
import nl.vdzon.hkh.zoekproeftuin.article.model.*
import nl.vdzon.hkh.zoekproeftuin.openrouter.RouterStream
import nl.vdzon.hkh.zoekproeftuin.search.Search
import nl.vdzon.hkh.zoekproeftuin.search.model.SearchQuery
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper
import java.util.concurrent.Executors

@Service
internal class AnswerService(private val quick: QuickAnswer, private val search: Search,
                             private val sources: TrialSources, private val router: RouterStream,
                             private val json: ObjectMapper) : ArchiveAnswer {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun answer(question: String, send: (Update) -> Unit) {
        Executors.newVirtualThreadPerTaskExecutor().use { pool ->
            val start = System.nanoTime()
            val found = pool.submit<List<Long>> { candidates(question) }
            val proposal = runCatching { quick.find(question) }.getOrNull()
            send(Update("quick",proposal?.text.orEmpty()))
            log.info("stap=eerste_antwoord duurMs={} beschikbaar={}",(System.nanoTime()-start)/1000000,proposal!=null)
            val ids = listOfNotNull(proposal?.documentId) + found.get()
            val docs = select(ids.distinct())
            send(Update("sources",docs.mapIndexed { i,d -> Reference(i+1,d.collection,d.number,d.title) }))
            if (docs.isEmpty()) return
            val research = Research(question,docs,router,json,send)
            val checks = pool.submit { guard("verification",send) { research.verify(proposal?.text) } }
            guard("article",send) { research.write() }
            checks.get()
        }
    }

    private fun candidates(question: String): List<Long> {
        val result = search.search(SearchQuery(question))
        val combined = result.rankings.first { it.method=="combined" }.hits
        val names = result.terms.filter { it.length >= 5 && it !in setOf("wanneer","gebouwd","geschiedenis") }
        val direct = if (names.size == 1) sources.search(names.single(),0) else emptyList()
        val specific = direct.filter { doc ->
            result.terms.filterNot { it == "wanneer" }.all { term -> doc.fields.values.any { it.contains(term,true) } }
        }
        return specific.sortedByDescending { it.fields["ocr"]?.length ?: 0 }.take(2).map { it.id } +
            combined.take(12).map { it.documentId }
    }

    /** Houd documenten heel. Een bron die niet meer past valt buiten deze selectie. */
    private fun select(ids: List<Long>): List<TrialDocument> {
        val current = sources.currentIds().toSet()
        val seen = mutableSetOf<String>()
        var remaining = 60000
        return ids.asSequence().filter { it in current }.mapNotNull(sources::find).filter { doc ->
            val content = doc.fields.values.joinToString(" ")
            val key = (doc.fields["ocr"] ?: doc.fields["description"] ?: content).lowercase().filter { it.isLetterOrDigit() }
            if (content.length > remaining || !seen.add(key)) false else {
                remaining -= content.length
                true
            }
        }.take(6).toList()
    }

    private fun guard(name: String, send: (Update) -> Unit, work: () -> Unit) {
        try {
            work()
        } catch (e: Exception) {
            log.warn("stap={} fout={}",name,e.javaClass.simpleName)
            send(Update("failed",name))
        }
    }
}
