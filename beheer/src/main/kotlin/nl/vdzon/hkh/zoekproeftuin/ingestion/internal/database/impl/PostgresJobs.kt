package nl.vdzon.hkh.zoekproeftuin.ingestion.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.database.JobRepository
import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model.CollectionStatus
import nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model.JobOutcome
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper

@Repository
@Profile("trial")
internal class PostgresJobs(private val db: JdbcTemplate, private val json: ObjectMapper) : JobRepository {
    // De sessie houdt geen transactie open. PostgreSQL geeft het slot vrij bij procesuitval.
    override fun lock(): AutoCloseable {
        val connection = requireNotNull(db.dataSource).connection
        try {
            connection.createStatement().use { statement ->
                statement.executeQuery("select pg_try_advisory_lock(8875, 12)").use {
                    check(it.next() && it.getBoolean(1)) { "Import draait al" }
                }
            }
        } catch (error: Exception) {
            connection.close()
            throw error
        }
        return AutoCloseable {
            connection.use { it.createStatement().use { s -> s.execute("select pg_advisory_unlock(8875, 12)") } }
        }
    }

    @Transactional
    override fun reconcile(current: Map<String, List<Long>>, completed: Set<Long>) {
        val entries = current.flatMap { (collection, ids) ->
            ids.map { id -> mapOf("document_id" to id, "collection" to collection, "done" to (id in completed)) }
        }
        db.execute("""create temporary table current_jobs(
            document_id bigint primary key, collection text, done boolean
        ) on commit drop""")
        db.update("""insert into current_jobs select * from jsonb_to_recordset(?::jsonb)
            as j(document_id bigint, collection text, done boolean)""", json.writeValueAsString(entries))
        db.update("""update ingestion.job j set status='SUPERSEDED', finished_at=now()
            where status<>'SUPERSEDED' and not exists
                (select from current_jobs c where c.document_id=j.document_id)""")
        db.update("""
            insert into ingestion.job as j(document_id,collection,status)
            select document_id,collection,case when done then 'DONE' else 'PENDING' end from current_jobs
            on conflict(document_id) do update set
                status=case when excluded.status='DONE' then 'DONE' else 'RETRY' end,
                issue=case when excluded.status='DONE' then null else 'Onderbroken of heropend' end,
                finished_at=now()
            where j.status in ('RUNNING','SUPERSEDED')
               or (j.status='DONE') <> (excluded.status='DONE')
        """)
    }

    override fun pending() = db.queryForList(
        "select document_id from ingestion.job where status in ('PENDING','RETRY')", Long::class.java
    ).toSet()

    override fun counts() = db.query("""
        select collection, count(*) filter(where status='DONE') as processed,
               count(*) as total, count(*) filter(where status='REVIEW') as review
        from ingestion.job where status<>'SUPERSEDED' group by collection
    """) { row, _ -> row.getString("collection") to
        CollectionStatus(row.getInt("processed"), row.getInt("total"), row.getInt("review")) }.toMap()

    override fun status(id: Long) =
        db.queryForList("select status from ingestion.job where document_id=?", String::class.java, id).singleOrNull()

    override fun begin(id: Long, manual: Boolean) = db.update("""
        update ingestion.job set status='RUNNING', attempts=attempts+1,
            started_at=now(), finished_at=null, issue=null
        where document_id=? and (status in ('PENDING','RETRY') or (? and status='REVIEW'))
    """, id, manual) == 1

    override fun finish(id: Long, outcome: JobOutcome, issue: String?) {
        check(db.update("""
            update ingestion.job set status=case when ?='RETRY' and attempts>=3 then 'REVIEW' else ? end,
                issue=?, finished_at=now()
            where document_id=? and status='RUNNING'
        """, outcome.name, outcome.name, issue, id) == 1)
    }
}
