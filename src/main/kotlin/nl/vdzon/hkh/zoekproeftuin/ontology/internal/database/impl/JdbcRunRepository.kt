package nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.RunRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.QueuePlan
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Run
import nl.vdzon.hkh.zoekproeftuin.ontology.model.OntologyProgress
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

/** Beheert de ene proef en haar geordende wachtrij. De aanroeper bepaalt de transactiegrens. */
@Repository
internal class JdbcRunRepository(private val db: JdbcTemplate) : RunRepository {
    override fun isRunning() = db.queryForObject("select state from ontology.ontology_run", String::class.java) == "RUNNING"

    /** Houd de proef vergrendeld totdat de nieuwe wachtrij of reservering is vastgelegd. */
    override fun lockState() = db.queryForObject("select state from ontology.ontology_run for update", String::class.java)!!

    override fun prepare(plan: QueuePlan) {
        if (plan.flatList) installFlatList()
        val positions = plan.sourceIds.mapIndexed { index, id -> arrayOf<Any>(index + 1, id) }
        db.batchUpdate("insert into ontology.ontology_queue(position,source_id) values (?,?)", positions)
        db.update("update ontology.ontology_run set state='PAUSED',every_n=?,budget=?,separate_fields=?,collection_rules=?,flat_list=?,batch_review=?",
            plan.interval, plan.budget, plan.separateFields, plan.collectionRules, plan.flatList, plan.batchReview)
    }

    /** Alleen binnen de vergrendelde voorbereiding van een lege proef. */
    private fun installFlatList() {
        check(lockState() == "DRAFT")
        val lines = requireNotNull(javaClass.getResource("/startlist.jsonl")).readText().lines()
        val rows = lines.filter(String::isNotBlank).map { arrayOf<Any>(it) }
        check(rows.isNotEmpty())
        db.update("delete from ontology.ontology_type")
        db.batchUpdate("""
            insert into ontology.ontology_type(kind,name,definition,aliases,direction,reverse_terms)
            select kind,name,definition,aliases,direction,inverse
            from jsonb_to_record(?::jsonb) as t(
                kind text,name text,definition text,aliases text[],direction text,inverse text[]
            )
        """, rows)
        recordGrowth(0)
    }

    override fun resume(): Boolean = db.update("""
        update ontology.ontology_run set state='RUNNING',issue=null where state='PAUSED'
        and budget>0 and exists(select from ontology.ontology_queue)
        and not exists(select from ontology.ontology_call where status='BUSY')
    """) == 1

    override fun pause(reason: String?): Boolean =
        db.update("update ontology.ontology_run set state='PAUSED',issue=? where state='RUNNING'", reason) == 1

    override fun fail(reason: String) {
        db.update("update ontology.ontology_run set state='ERROR',issue=?", reason)
    }

    override fun complete() {
        db.update("update ontology.ontology_run set state='DONE'")
    }

    override fun pendingSourceId(position: Int): String = db.queryForObject(
        "select source_id from ontology.ontology_queue where position=? and not completed", String::class.java, position
    )!!

    override fun markProcessed(position: Int) {
        val sql = "update ontology.ontology_queue set completed=true where position=? and not completed"
        check(db.update(sql, position) == 1)
    }

    override fun markReviewed(position: Int) {
        db.update("update ontology.ontology_run set reviewed=?", position)
    }

    /** De controle vervangt de voorlopige telling op dezelfde positie. */
    override fun recordGrowth(position: Int) {
        db.update("delete from ontology.ontology_growth where position=?", position)
        db.update("""
            insert into ontology.ontology_growth select ?,count(*),sum(cardinality(aliases))
            from ontology.ontology_type where status in ('ACTIVE','NEW')
        """, position)
    }

    override fun current(): Run = db.queryForObject("""
        select state,every_n,budget,issue,reviewed,separate_fields,collection_rules,flat_list,batch_review,
          (select count(*) from ontology.ontology_queue where completed) as processed,
          (select count(*) from ontology.ontology_queue) as planned,
          spent,reserved,tokens_in,tokens_out,elapsed
        from ontology.ontology_run cross join (
          select sum(cost) spent,sum(reserved) reserved,sum(tokens_in) tokens_in,
                 sum(tokens_out) tokens_out,sum(duration_ms) elapsed from ontology.ontology_call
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
        Run(progress, row.getInt("reviewed"), row.getBoolean("separate_fields"), row.getBoolean("collection_rules"),
            row.getBoolean("flat_list"), row.getBoolean("batch_review"))
    }!!
}
