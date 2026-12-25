package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import java.util.UUID
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.PromptType
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.collections.CollectionExtractor
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.FieldHit
import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.ClassificationInput
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Job
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.PendingCall
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Proposal
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Reservation
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.ReviewInput
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Run
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Usage
import nl.vdzon.hkh.zoekproeftuin.source.model.PublicSource
import nl.vdzon.hkh.zoekproeftuin.source.PublicSources
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.ObjectMapper

/** Verwerkt per stap één bron met Terra of één groep voorstellen met Astra. */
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

    override fun progress() = runs.current().progress

    override fun setRunning(running: Boolean): Boolean {
        if (!running) return runs.pause()
        return client.ready() && runs.resume()
    }

    /** De betaalde aanroep vindt buiten de transactie plaats, pas na de reservering. */
    @Scheduled(fixedDelay = 250)
    fun tick() {
        if (!runs.isRunning()) return
        if (!client.ready()) {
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
            val response = client.send(job.request.body)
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
        return planNextSource(run)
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
        val request = Reservation(run.processed, Model.ASTRA, Model.ASTRA.request(input, json, flatList = run.flatList))
        return reserve(run, request)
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
        run: Run, request: Reservation, source: PublicSource? = null, evidence: List<FieldHit> = emptyList()
    ): Job? {
        if (!run.canReserve(request.amount)) {
            runs.pause("Budget bereikt")
            return null
        }
        val id = calls.reserve(MDC.get("queryId"), request)
        log.info("stap=gereserveerd aanvraag={} positie={} model={} microUsd={}",
            id, request.position, request.model, request.amount)
        return Job(id, request, source, evidence, run.flatList)
    }

    /** Ook een onvolledig antwoord kan geld kosten. Bewaar het vóór de inhoudelijke controle. */
    private fun recordUsage(job: Job, response: String, ms: Long): String {
        val answer = json.readTree(response)
        val usage = answer.path("usage")
        val input = usage.path("prompt_tokens").asInt(-1)
        val output = usage.path("completion_tokens").asInt(-1)
        require(input > 0 && output >= 0)
        val cost = job.model.cost(input, output)
        calls.recordResponse(job.id, response, Usage(input, output, cost, ms))
        log.info("stap=antwoord aanvraag={} in={} uit={} microUsd={}", job.id, input, output, cost)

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
            Model.ASTRA -> {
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
