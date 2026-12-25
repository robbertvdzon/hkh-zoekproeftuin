package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import nl.vdzon.hkh.zoekproeftuin.ontology.OntologyProgress
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

/** De wachtrij begint bij positie 1. Na de laatste bron volgt nog één controle. */
internal data class Run(val progress: OntologyProgress, val reviewed: Int, val separateFields: Boolean = false) {
    val processed = progress.processed
    val nextPosition = processed + 1
    val allSourcesRead = processed == progress.planned
    val reviewDue = processed > reviewed && (allSourcesRead || processed % progress.interval == 0)

    /** Alle bedragen zijn miljoensten van een dollar, inclusief open reserveringen. */
    fun canReserve(amount: Long) = amount <= progress.budget - progress.spent - progress.reserved
}

internal data class QueuePlan(val sourceIds: List<String>, val interval: Int, val budget: Long, val separateFields: Boolean = false)

/** Beheert de ene proef en haar geordende wachtrij. De aanroeper bepaalt de transactiegrens. */
@Repository
internal class RunRepository(private val db: JdbcTemplate) {
    fun isRunning() = db.queryForObject("select state from ontology_run", String::class.java) == "RUNNING"

    /** Houd de proef vergrendeld totdat de nieuwe wachtrij of reservering is vastgelegd. */
    fun lockState() = db.queryForObject("select state from ontology_run for update", String::class.java)!!

    fun prepare(plan: QueuePlan) {
        val positions = plan.sourceIds.mapIndexed { index, id -> arrayOf<Any>(index + 1, id) }
        db.batchUpdate("insert into ontology_queue(position,source_id) values (?,?)", positions)
        db.update("update ontology_run set state='PAUSED',every_n=?,budget=?,separate_fields=?",
            plan.interval, plan.budget, plan.separateFields)
    }

    fun resume(): Boolean = db.update("""
        update ontology_run set state='RUNNING',issue=null where state='PAUSED'
        and budget>0 and exists(select from ontology_queue)
        and not exists(select from ontology_call where status='BUSY')
    """) == 1

    fun pause(reason: String? = null): Boolean =
        db.update("update ontology_run set state='PAUSED',issue=? where state='RUNNING'", reason) == 1

    fun fail(reason: String) {
        db.update("update ontology_run set state='ERROR',issue=?", reason)
    }

    fun complete() {
        db.update("update ontology_run set state='DONE'")
    }

    fun pendingSourceId(position: Int): String = db.queryForObject(
        "select source_id from ontology_queue where position=? and not completed", String::class.java, position
    )!!

    fun markProcessed(position: Int) {
        val sql = "update ontology_queue set completed=true where position=? and not completed"
        check(db.update(sql, position) == 1)
    }

    fun markReviewed(position: Int) {
        db.update("update ontology_run set reviewed=?", position)
    }

    /** De controle vervangt de voorlopige telling op dezelfde positie. */
    fun recordGrowth(position: Int) {
        db.update("delete from ontology_growth where position=?", position)
        db.update("""
            insert into ontology_growth select ?,count(*),sum(cardinality(aliases))
            from ontology_type where status in ('ACTIVE','NEW')
        """, position)
    }

    fun current(): Run = db.queryForObject("""
        select state,every_n,budget,issue,reviewed,separate_fields,
          (select count(*) from ontology_queue where completed) as processed,
          (select count(*) from ontology_queue) as planned,
          spent,reserved,tokens_in,tokens_out,elapsed
        from ontology_run cross join (
          select sum(cost) spent,sum(reserved) reserved,sum(tokens_in) tokens_in,
                 sum(tokens_out) tokens_out,sum(duration_ms) elapsed from ontology_call
        ) usage
    """) { row, _ ->
        val progress = OntologyProgress(
            state = row.getString("state"),
            processed = row.getInt("processed"),
            planned = row.getInt("planned"),
            interval = row.getInt("every_n"),
            budget = row.getLong("budget"),
            spent = row.getLong("spent"),
            reserved = row.getLong("reserved"),
            tokensIn = row.getLong("tokens_in"),
            tokensOut = row.getLong("tokens_out"),
            elapsedMs = row.getLong("elapsed"),
            issue = row.getString("issue")
        )
        Run(progress, row.getInt("reviewed"), row.getBoolean("separate_fields"))
    }!!
}
