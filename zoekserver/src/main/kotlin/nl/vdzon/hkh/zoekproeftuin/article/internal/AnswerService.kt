package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.internal.database.SessionRepository
import nl.vdzon.hkh.zoekproeftuin.article.model.*
import nl.vdzon.hkh.zoekproeftuin.openrouter.RouterStream
import nl.vdzon.hkh.zoekproeftuin.search.Search
import nl.vdzon.hkh.zoekproeftuin.search.model.*
import nl.vdzon.hkh.zoekproeftuin.article.internal.model.Reading
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper
import java.util.concurrent.*

internal fun interface AnswerProcessor {
    fun process(request: Request, send: (Update) -> Unit)
}

@Service
internal class AnswerService(private val quick: QuickAnswer, private val search: Search,
                             private val selection: SourceSelection, private val photos: PhotoLinks,
                             private val sources: TrialSources, private val router: RouterStream, private val json: ObjectMapper, private val store: SessionRepository) : AnswerProcessor {
    override fun process(request: Request, send: (Update) -> Unit) {
        val cached = CheckpointRouter(router,store,request.id)
        val run = AnswerRun(quick,search,selection,photos,sources,cached,json,store,request.id)
        if (request.chat != null) {
            run.chat(request.question,requireNotNull(request.continuation),request.chat,send)
        } else run.answer(request.question,request.literal,request.continuation,request.adjustment,send)
    }
}

private class AnswerRun(private val quick: QuickAnswer, private val search: Search,
                             private val selection: SourceSelection, private val photos: PhotoLinks,
                             private val sources: TrialSources, private val router: RouterStream, private val json: ObjectMapper, private val store: SessionRepository,
                        private val job: java.util.UUID) {
    private val log = LoggerFactory.getLogger(javaClass)

    private val recent = RecentReadings(store)

    private fun <T:Any> step(name: String, type: Class<T>, work: () -> T): T =
        store.read(job,name,type) ?: work().also { store.save(job,name,it) }

    private fun find(query: String) = step("search",SearchResult::class.java) { search.search(SearchQuery(query)) }

    fun chat(question: String, key: String, message: String, send: (Update) -> Unit) {
        val reading = recent.lookup(key,question)
        if (reading == null || reading.pending != null || reading.paragraphs.isEmpty() ||
            !sources.currentIds().containsAll(reading.ids)) return send(Update("expired",true))
        val docs = reading.ids.map { sources.find(it) ?: return send(Update("expired",true)) }
        val subject = reading.topic.name ?: reading.plan.subject
        send(Update("searching",docs.size))
        val result = runCatching { find(EditSources.query(subject ?: question,message)) }.getOrNull()
        val extras = result?.rankings?.firstOrNull { it.method == "combined" }?.hits.orEmpty()
            .asSequence().map { it.documentId }.filterNot { it in reading.ids }.distinct().mapNotNull(sources::find)
        val expanded = EditSources.append(docs,extras,subject)
        send(Update("additional",if (result == null) -1 else expanded.size - docs.size))
        val research = Research(question,expanded,router,json,send,reading.topic,reading.plan)
        guard("chat",send) {
            val turn = research.discuss(reading,message)
            val next = reading.copy(ids = expanded.map { it.id }, created = System.currentTimeMillis(),
                conversation = (reading.conversation + turn).takeLast(12))
            send(Update("references",expanded.mapIndexed { i,d -> Reference(i+1,d.collection,d.number,d.title) }))
            send(Update("reply",turn.replies))
            send(Update("conversation",recent.remember(next)))
        }
        send(Update("cost",research.cost(result?.vectorCostUsd)))
    }

    fun answer(question: String, literal: Boolean, continuation: String?, adjustment: String?, send: (Update) -> Unit) {
        if (adjustment != null) return adjust(question, requireNotNull(continuation), adjustment, send)
        if (continuation != null) return expand(question, continuation, send)
        val start = System.nanoTime()
        val topic = quick.topic(question,literal)
        send(Update("topic",topic))
        if (topic.alternatives.size > 1) return
        Executors.newVirtualThreadPerTaskExecutor().use { pool ->
            val savedPlan = store.read(job,"classification",Analysis::class.java)
            val analysis = pool.submit<Analysis> { savedPlan ?: QuestionAnalysis(router, json).analyse(topic) }
            val found = pool.submit<SearchResult> { find(topic.question) }
            val named = pool.submit(Callable { selection.named(topic) })
            val graph = pool.submit<Proposal?> {
                if (topic.residents || topic.office != null) null else quick.find(topic.question)
            }

            val early = QuestionAnalysis.directDate(topic)
            val immediate = if (early) publishProposal(graph, send) else null
            val (plan, cost) = step("classification",Analysis::class.java) { classify(analysis, topic) }
            send(Update("plan", plan))
            val proposal = if (plan.concrete && !early) publishProposal(graph, send) else immediate
            log.info("stap=vraaganalyse concreet={} duurMs={} voorstel={}", plan.concrete,
                (System.nanoTime() - start) / 1000000, proposal != null)

            val subject = if (topic.name == null && plan.subject != null)
                topic.copy(name = plan.subject) else topic
            val extra = if (subject != topic) selection.named(subject) else named.get()
            val result = found.get()
            val docs = selection.select(topic, result, proposal?.documentId, extra, plan)
            val refs = docs.mapIndexed { i,d -> Reference(i+1,d.collection,d.number,d.title) }
            send(Update("sources",refs))
            val research = Research(topic.question, docs, router, json, send, topic, plan, cost, compact = selection.excerpts(docs), dynamic = selection.dynamic)
            if (docs.isEmpty()) return send(Update("cost",research.cost(result.vectorCostUsd)))
            if (plan.concrete) {
                guard("verification", send) { research.verify(proposal?.text) }
                val dates = ConstructionDates.find(topic.question, docs)
                if (dates.distinctBy { it.date }.size > 1) send(Update("dates", dates))
                val reading = Reading(question, topic, plan, docs.map { it.id }, research.confirmedFacts())
                send(Update("cost", research.cost(result.vectorCostUsd)))
                send(Update("more", recent.remember(reading)))
                return
            }
            val checks = pool.submit { guard("verification",send) { research.verify(proposal?.text) } }
            loadPhotos(pool, refs, send)
            guard("article",send) { research.write(checkpoint = store, job = job) }
            checks.get()
            send(Update("cost",research.cost(result.vectorCostUsd)))
            saveArticle(Reading(question, topic, plan, docs.map { it.id }, emptyList()), research, send)
        }
    }

    private fun expand(question: String, key: String, send: (Update) -> Unit) {
        val reading = recent.lookup(key, question) ?: return send(Update("expired", true))
        val current = sources.currentIds().toSet()
        if (!current.containsAll(reading.ids)) return send(Update("expired", true))
        val docs = reading.ids.map { sources.find(it) ?: return send(Update("expired", true)) }
        reading.pending?.let { pending ->
            val research = Research(question, docs, router, json, send, reading.topic, reading.plan)
            guard("audit", send) { research.resume(pending) }
            if (pending.request != null && research.pending == null) {
                research.reportEdit(pending.request,reading.paragraphs,pending.tasks)
                send(Update("references", docs.mapIndexed { i,d -> Reference(i+1,d.collection,d.number,d.title) }))
            }
            saveArticle(reading.copy(pending = null), research, send)
            send(Update("cost", research.cost(java.math.BigDecimal.ZERO)))
            return
        }
        if (reading.paragraphs.isNotEmpty()) return send(Update("expired", true))
        val plan = reading.plan.copy(concrete = false)
        val research = Research(question, docs, router, json, send, reading.topic, plan, expanded = true, compact = selection.excerpts(docs), dynamic = selection.dynamic)
        send(Update("plan", plan))
        Executors.newVirtualThreadPerTaskExecutor().use { pool ->
            loadPhotos(pool, docs.mapIndexed { i, d -> Reference(i+1, d.collection, d.number, d.title) }, send)
            guard("article", send) { research.write(reading.facts,store,job) }
        }
        saveArticle(reading.copy(plan = plan), research, send)
        send(Update("cost", research.cost(java.math.BigDecimal.ZERO)))
    }

    private fun loadPhotos(pool: ExecutorService, refs: List<Reference>, send: (Update) -> Unit) {
        refs.filter { it.collection == "beeldbank" }.take(8).forEach { ref ->
            pool.submit { runCatching { photos.find(ref) }.getOrNull()?.let { send(Update("photo", it)) } }
        }
    }

    private fun saveArticle(reading: Reading, research: Research, send: (Update) -> Unit) {
        research.pending?.let {
            val key = recent.remember(reading.copy(pending = it, created = System.currentTimeMillis()))
            return send(Update("resume", key))
        }
        if (research.checkedArticle.isEmpty()) return
        val version = reading.copy(facts = research.articleFacts, paragraphs = research.checkedArticle,
            created = System.currentTimeMillis())
        send(Update("edition", Edition(recent.remember(version), version.paragraphs, version.facts)))
    }

    private fun adjust(question: String, key: String, request: String, send: (Update) -> Unit) {
        val reading = recent.lookup(key, question)
        if (reading == null || reading.pending != null || reading.paragraphs.isEmpty() || !sources.currentIds().containsAll(reading.ids))
            return send(Update("expired", true))
        val docs = reading.ids.map { sources.find(it) ?: return send(Update("expired", true)) }
        send(Update("searching", docs.size))
        val focus = reading.topic.name ?: reading.plan.subject ?: question
        val planner = EditPlanner(router,json,sources,photos)
        val edit = planner.analyse(request,send)
        planner.illustrate(edit, reading.topic.name ?: reading.plan.subject, send)
        if (edit.text.isBlank()) return
        val query = EditSources.query(focus, edit.text)
        val result = runCatching { find(query) }.getOrNull()
        val extras = result?.rankings?.firstOrNull { it.method == "combined" }?.hits.orEmpty()
            .asSequence().map { it.documentId }.filterNot { it in reading.ids }.distinct()
            .mapNotNull(sources::find)
        val subject = reading.topic.name ?: reading.plan.subject
        val terms = edit.tasks.map { it.term }.filter { it.isNotBlank() }.distinct()
            .ifEmpty { listOf(edit.keyword).filter { it.isNotBlank() } }
        val targeted = if (subject.isNullOrBlank()) emptyList() else terms.map { term ->
            sources.search(term,0).filter { doc ->
                doc.id !in reading.ids && doc.fields.values.any { EditSources.matches(it,subject,term) }
            }.take(6)
        }
        // Eerst één bron per wens, dan de tweede per wens, enzovoort.
        val literal = (0 until 6).asSequence().flatMap { rank -> targeted.mapNotNull { it.getOrNull(rank) } }
        val expanded = EditSources.append(docs, literal + extras, subject, terms)
        send(Update("additional", if (result == null) -1 else expanded.size - docs.size))
        val research = Research(question, expanded, router, json, send, reading.topic, reading.plan)
        guard("adjustment", send) {
            research.adjust(reading.paragraphs, reading.facts, edit.text, edit.tasks)
            research.reportEdit(request,reading.paragraphs,edit.tasks)
            if (research.checkedArticle.isEmpty() || research.checkedArticle == reading.paragraphs) {
                send(Update("unchanged", true))
            } else {
                send(Update("references", expanded.mapIndexed { i,d -> Reference(i+1,d.collection,d.number,d.title) }))
                saveArticle(reading.copy(ids = expanded.map { it.id }), research, send)
            }
        }
        if (research.pending != null) saveArticle(reading.copy(ids = expanded.map { it.id }), research, send)
        send(Update("cost", research.cost(result?.vectorCostUsd)))
    }

    private fun publishProposal(graph: Future<Proposal?>, send: (Update) -> Unit): Proposal? {
        val proposal = runCatching { graph.get() }.getOrNull()
        send(Update("quick", proposal?.text.orEmpty()))
        return proposal
    }

    private fun classify(task: Future<Analysis>, topic: Topic): Analysis {
        return try {
            task.get(1800, TimeUnit.MILLISECONDS)
        } catch (failure: Exception) {
            task.cancel(true)
            log.warn("stap=vraaganalyse terugval={}", failure.javaClass.simpleName)
            Analysis(QuestionAnalysis.fallback(topic), null)
        }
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
