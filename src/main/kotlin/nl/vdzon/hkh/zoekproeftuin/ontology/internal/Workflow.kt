package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.ontology.OntologyProgress
import nl.vdzon.hkh.zoekproeftuin.source.PublicSources
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.ObjectMapper
import java.util.UUID

internal data class Job(
    val id: Long, val position: Int, val model: Model, val body: String,
    val source: String? = null, val text: String? = null
)

@Service
@EnableScheduling
internal class Workflow(
    private val db: JdbcTemplate, private val tx: TransactionTemplate, private val json: ObjectMapper,
    private val sources: PublicSources, private val classification: Classification, private val review: Review,
    private val client: ModelClient
) : Ontology {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun progress() = db.queryForObject("""
        select state,every_n,budget,issue,
          (select count(*) from ontology_queue where completed) as processed,
          (select count(*) from ontology_queue) as planned,
          spent,reserved,tokens_in,tokens_out,elapsed
        from ontology_run cross join (
          select sum(cost) spent,sum(reserved) reserved,sum(tokens_in) tokens_in,
                 sum(tokens_out) tokens_out,sum(duration_ms) elapsed from ontology_call
        ) usage
    """) { r,_ -> OntologyProgress(
        r.getString("state"),r.getInt("processed"),r.getInt("planned"),r.getInt("every_n"),
        r.getLong("budget"),r.getLong("spent"),r.getLong("reserved"),r.getLong("tokens_in"),
        r.getLong("tokens_out"),r.getLong("elapsed"),r.getString("issue")
    ) }!!

    override fun setRunning(running: Boolean): Boolean {
        if (!running) return db.update("update ontology_run set state='PAUSED' where state='RUNNING'")==1
        return client.ready() && db.update("""
            update ontology_run set state='RUNNING',issue=null where state='PAUSED'
            and budget>0 and exists(select from ontology_queue)
            and not exists(select from ontology_call where status='BUSY')
        """)==1
    }

    /** De reservering wordt gecommit vóór de externe aanroep. Nooit automatisch opnieuw factureren. */
    @Scheduled(fixedDelay = 1000)
    fun tick() {
        if (db.queryForObject("select state from ontology_run",String::class.java)!="RUNNING") return
        if (!client.ready()) {
            db.update("update ontology_run set state='PAUSED',issue='API-sleutel ontbreekt' where state='RUNNING'")
            return
        }
        MDC.putCloseable("queryId",UUID.randomUUID().toString()).use {
            var job: Job? = null
            val start = System.nanoTime()
            try {
                job = tx.execute { plan() } ?: return
                val response = client.send(job.body)
                val ms = (System.nanoTime()-start)/1_000_000
                val content = recordUsage(job,response,ms)
                tx.executeWithoutResult { finish(job,content) }
                log.info("stap=opgeslagen aanvraag={} positie={} model={} duurMs={}",job.id,job.position,job.model,ms)
            } catch (e: Exception) {
                val issue = if (e is ProviderFailure) "HTTP ${e.status}" else e.javaClass.simpleName
                tx.executeWithoutResult {
                    db.update("update ontology_call set status='FAILED' where id=?",job?.id)
                    db.update("update ontology_run set state='ERROR',issue=?",issue)
                }
                log.error("stap=gestopt aanvraag={} fout={} duurMs={}",job?.id,issue,(System.nanoTime()-start)/1_000_000)
            }
        }
    }

    private fun plan(): Job? {
        val state = db.queryForObject("select state from ontology_run for update",String::class.java)
        // Ook na een crash blokkeert een open reservering een tweede externe aanroep.
        db.update("""
            update ontology_run set state='ERROR',issue='Onbevestigde aanvraag'
            where exists(select from ontology_call where status='BUSY' and created_at<now()-interval '10 minutes')
        """)
        if (state!="RUNNING" || db.queryForObject("select count(*) from ontology_call where status='BUSY'",Int::class.java)!=0) return null
        val run = progress()
        val n = run.processed
        val reviewed = db.queryForObject("select reviewed from ontology_run",Int::class.java)!!
        if (n>reviewed && (n%run.interval==0 || n==run.planned)) {
            val changes = review.changes()
            if (changes.isNotEmpty()) return reserve(run,n,Model.ASTRA,mapOf("changes" to changes))
            db.update("update ontology_run set reviewed=?",n)
            log.info("stap=controle_overgeslagen positie={} wijzigingen=0",n)
        }
        if (n==run.planned) {
            db.update("update ontology_run set state='DONE'")
            return null
        }
        val id = db.queryForObject("select source_id from ontology_queue where position=? and not completed",String::class.java,n+1)!!
        val source = requireNotNull(sources.findPublicText(id))
        return reserve(run,n+1,Model.TERRA,mapOf("text" to source.text))?.copy(source=id,text=source.text)
    }

    private fun reserve(run: OntologyProgress, n: Int, model: Model, input: Map<String,Any>): Job? {
        val body = model.request(input + ("types" to classification.types()),json)
        val amount = model.reserve(body)
        if (amount+run.spent+run.reserved>run.budget) {
            db.update("update ontology_run set state='PAUSED',issue='Budget bereikt'")
            return null
        }
        val id = db.queryForObject("""
            insert into ontology_call(query_id,position,model,request,reserved)
            values (?::uuid,?,?,?::jsonb,?) returning id
        """,Long::class.java,MDC.get("queryId"),n,model.code,body,amount)!!
        log.info("stap=gereserveerd aanvraag={} positie={} model={} microUsd={}",id,n,model,amount)
        return Job(id,n,model,body)
    }

    private fun recordUsage(job: Job, response: String, ms: Long): String {
        val answer = json.readTree(response)
        val usage = answer.path("usage")
        val input = usage.path("prompt_tokens").asInt(-1)
        val output = usage.path("completion_tokens").asInt(-1)
        require(input>0 && output>=0)
        val cost = job.model.cost(input,output)
        db.update("""
            update ontology_call set response=?::jsonb,duration_ms=?,tokens_in=?,tokens_out=?,cost=?,reserved=0 where id=?
        """,response,ms,input,output,cost,job.id)
        log.info("stap=antwoord aanvraag={} in={} uit={} microUsd={}",job.id,input,output,cost)
        val choice = answer.path("choices").path(0)
        check(choice.path("finish_reason").asString()=="stop")
        return choice.path("message").path("content").asString()
    }

    private fun finish(job: Job,content: String) {
        when (job.model) {
            Model.TERRA -> classification.apply(job,content)
            Model.ASTRA -> {
                review.apply(job,content)
                db.update("delete from ontology_growth where position=?",job.position)
            }
        }
        db.update("""
            insert into ontology_growth select ?,count(*),sum(cardinality(aliases))
            from ontology_type where status in ('ACTIVE','NEW')
        """,job.position)
        db.update("update ontology_call set status='DONE' where id=?",job.id)
    }
}
