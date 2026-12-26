package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import java.util.UUID
import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.collections.CollectionExtractor
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.CallRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.RunRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.BatchSource
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.ClassificationInput
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.FieldHit
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Job
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.PendingCall
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.PromptType
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Proposal
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Reservation
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.ReviewInput
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Run
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Usage
import nl.vdzon.hkh.zoekproeftuin.source.PublicSources
import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.ObjectMapper

/** Verwerkt per stap één bron, een groep bronnen of de controle van voorstellen. */
@Service
@EnableScheduling
internal class Workflow(
    private val runs: RunRepository,
    private val calls: CallRepository,
    private val sources: PublicSources,
    private val classification: Classification,
    private val review: Review,
    private val client: ModelClient,
    private val json: ObjectMapper,
    private val transactions: TransactionTemplate
) : Ontology {
    private val log = LoggerFactory.getLogger(javaClass)

    private val batches = BatchProcessing(runs, sources, classification, json)

    override fun progress() = runs.current().progress

    override fun setRunning(running: Boolean): Boolean {
        if (!running) return runs.pause()
        return client.ready(runs.current().batchReview) && runs.resume()
    }

    /** De betaalde aanroep vindt buiten de transactie plaats, pas na de reservering. */
    @Scheduled(fixedDelay = 250)
    fun tick() {
        if (!runs.isRunning()) return
        if (!client.ready(runs.current().batchReview)) {
            runs.pause("API-sleutel ontbreekt")
            return
        }
        MDC.putCloseable("queryId", UUID.randomUUID().toString()).use { processOneRequest() }
    }

    private fun processOneRequest() {
        val start = System.nanoTime()
        var job: Job? = null
        try {
            job = transactions.execute { plan() } ?: return
            val response = client.send(job.model, job.request.body)
            val content = recordUsage(job, response, elapsedMs(start))
            transactions.executeWithoutResult { finish(job, content) }
            log.info("stap=opgeslagen aanvraag={} positie={} model={} duurMs={}",
                job.id, job.position, job.model, elapsedMs(start))
        } catch (failure: Exception) {
            stop(job, failure, elapsedMs(start))
        }
    }

    /** Geeft alleen werk terug als de aanvraag veilig gereserveerd is. */
    private fun plan(): Job? {
        if (runs.lockState() != "RUNNING") return null
        if (previousCallBlocksProgress()) return null

        val run = runs.current()
        if (run.reviewDue) {
            val proposals = review.changes()
            if (proposals.isNotEmpty()) return planReview(run, proposals)
            skipEmptyReview(run)
        }

        if (run.allSourcesRead) {
            runs.complete()
            return null
        }
        return if (run.batchReview) planBatch(run) else planNextSource(run)
    }

    private fun previousCallBlocksProgress(): Boolean = when (calls.pending()) {
        PendingCall.NONE -> false
        PendingCall.BUSY -> true
        PendingCall.OVERDUE -> {
            runs.fail("Onbevestigde aanvraag")
            true
        }
    }

    private fun skipEmptyReview(run: Run) {
        runs.markReviewed(run.processed)
        log.info("stap=controle_overgeslagen positie={} wijzigingen=0", run.processed)
    }

    private fun promptTypes(run: Run): List<Any> {
        val types = classification.types()
        return if (run.flatList) types.map(::PromptType) else types
    }

    private fun planReview(run: Run, proposals: List<Proposal>): Job? {
        val input = ReviewInput(proposals, promptTypes(run))
        val model = if (run.batchReview) Model.FABLE else Model.ASTRA
        val request = Reservation(run.processed, model, model.request(input, json, flatList = run.flatList))
        return reserve(run, request)
    }

    private fun planBatch(run: Run): Job? {
        val batch = batches.next(run)
        val input = batches.input(batch)
        if (input.sources.isEmpty()) {
            batch.forEach { finishLocalSource(it.source.id, it.position, it.fields) }
            return null
        }
        val model = Model.TERRA_BATCH
        val request = Reservation(batch.last().position, model, model.request(input, json, flatList = true))
        log.info("stap=groep teksten={} lokaal={}", input.sources.size, batch.size - input.sources.size)
        return reserve(run, request, batch = batch)
    }

    private fun planNextSource(run: Run): Job? {
        val id = runs.pendingSourceId(run.nextPosition)
        val source = requireNotNull(sources.findPublicText(id, run.separateFields))
        val extractor = if (run.collectionRules) CollectionExtractor.forCollection(source.collection) else null
        val evidence = extractor?.extractMetadata(source) ?: FieldRules.extract(source.fields)
        log.info("stap=veldregels positie={} collectie={} treffers={}", run.nextPosition, source.collection, evidence.size)
        if (source.text.isBlank()) {
            finishLocalSource(id, run.nextPosition, evidence)
            return null
        }

        val input = ClassificationInput(source.text, promptTypes(run))
        val body = Model.TERRA.request(input, json, extractor?.instructions().orEmpty(), run.flatList)
        val request = Reservation(run.nextPosition, Model.TERRA, body)
        return reserve(run, request, source, evidence)
    }

    /** Zonder vrije tekst volstaan de veldregels en is geen reservering nodig. */
    private fun finishLocalSource(id: String, position: Int, evidence: List<FieldHit>) {
        classification.storeFields(id, evidence)
        runs.markProcessed(position)
        runs.recordGrowth(position)
        log.info("stap=alleen_velden positie={}", position)
    }

    private fun reserve(
        run: Run, request: Reservation, source: PublicSource? = null, evidence: List<FieldHit> = emptyList(),
        batch: List<BatchSource> = emptyList()
    ): Job? {
        if (!run.canReserve(request.amount)) {
            runs.pause("Budget bereikt")
            return null
        }
        val id = calls.reserve(MDC.get("queryId"), request)
        log.info("stap=gereserveerd aanvraag={} positie={} model={} microUsd={}",
            id, request.position, request.model, request.amount)
        return Job(id, request, source, evidence, run.flatList, batch)
    }

    /** Ook een onvolledig antwoord kan geld kosten. Bewaar het vóór de inhoudelijke controle. */
    private fun recordUsage(job: Job, response: String, ms: Long): String {
        val answer = json.readTree(response)
        val usage = answer.path("usage")
        val fable = job.model == Model.FABLE
        val input = usage.path(if (fable) "input_tokens" else "prompt_tokens").asInt(-1)
        val output = usage.path(if (fable) "output_tokens" else "completion_tokens").asInt(-1)
        require(input > 0 && output >= 0)
        val cost = job.model.cost(input, output)
        calls.recordResponse(job.id, response, Usage(input, output, cost, ms))
        log.info("stap=antwoord aanvraag={} in={} uit={} microUsd={}", job.id, input, output, cost)

        if (fable) {
            check(answer.path("stop_reason").asString() == "end_turn")
            return answer.path("content").filter { it.path("type").asString() == "text" }
                .joinToString("") { it.path("text").asString() }.trim()
                .removePrefix("```json").removeSuffix("```").trim()
        }
        val choice = answer.path("choices").path(0)
        check(choice.path("finish_reason").asString() == "stop")
        return choice.path("message").path("content").asString()
    }

    private fun finish(job: Job, content: String) {
        when (job.model) {
            Model.TERRA -> {
                classification.storeFields(requireNotNull(job.source).id, job.evidence)
                classification.apply(job, content)
                runs.markProcessed(job.position)
            }
            Model.TERRA_BATCH -> batches.apply(job, content)
            Model.ASTRA, Model.FABLE -> {
                review.apply(job, content)
                runs.markReviewed(job.position)
            }
        }
        runs.recordGrowth(job.position)
        calls.complete(job.id)
    }

    private fun stop(job: Job?, failure: Exception, ms: Long) {
        val issue = if (failure is ProviderFailure) "HTTP ${failure.status}" else failure.javaClass.simpleName
        transactions.executeWithoutResult {
            if (job != null) calls.fail(job.id)
            runs.fail(issue)
        }
        log.error("stap=gestopt aanvraag={} fout={} duurMs={}", job?.id, issue, ms)
    }

    private fun elapsedMs(start: Long) = (System.nanoTime() - start) / 1_000_000
}
