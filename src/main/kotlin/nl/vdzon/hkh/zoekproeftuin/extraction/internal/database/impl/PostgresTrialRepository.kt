package nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.TrialRepository
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial.exactDate
import nl.vdzon.hkh.zoekproeftuin.extraction.model.GraphFact
import nl.vdzon.hkh.zoekproeftuin.extraction.model.GraphParticipant
import nl.vdzon.hkh.zoekproeftuin.extraction.model.ReadingHit
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import tools.jackson.databind.ObjectMapper

@Repository
@Profile("trial")
internal class PostgresTrialRepository(private val db: JdbcTemplate, private val json: ObjectMapper) : TrialRepository {
    override fun completed() = db.queryForList(
        "select document_id from extraction.run where status='gekozen'", Long::class.java
    ).toSet()

    override fun record(attempt: Attempt, checked: CheckedReading?) {
        val run = insertRun(attempt)
        if (checked == null) return
        val entities = checked.reading.entities.associate { it.key to insertEntity(checked, run, it) }
        checked.reading.claims.forEachIndexed { index, claim ->
            val id = insertClaim(checked, run, claim, index)
            claim.roles.forEach { (key, role) ->
                db.update("""
                    insert into extraction.participant(document_id,run_id,claim_id,role,entity_id) values(?,?,?,?,?)
                """, attempt.documentId, run, id, role, entities.getValue(key))
            }
        }
        checked.reading.stories.forEach { insertStory(checked, run, it) }
    }

    private fun insertRun(a: Attempt): Long {
        val status = when {
            a.raw == null -> "gepauzeerd"
            a.issue != null -> "ongeldig"
            else -> "gekozen"
        }
        if (status == "gekozen") {
            db.update("update extraction.run set status='vervangen' where document_id=? and status='gekozen'", a.documentId)
        }
        return id("""
            insert into extraction.run(document_id,method,model,prompt_version,catalog_version,status,
              input_snapshot,raw_result,input_tokens,output_tokens,duration_ms,error)
            values(?,?,?,?,'14-15',?,?::jsonb,?,?,?,?,?) returning id
        """, a.documentId,a.method,a.model,a.prompt,status,a.input,a.raw,a.inputTokens,a.outputTokens,a.duration,a.issue)
    }

    private fun insertEntity(result: CheckedReading, run: Long, e: NamedEntity): Long {
        val proof = result.proof.getValue(e.quotes)
        val type = result.types[e.type]?.takeIf { it.startsWith("E") }
        return id("""
            insert into extraction.entity(document_id,run_id,type_id,name,confidence,original_type,
                proof_status,passages,source_key) values(?,?,?,?,?,?,?,?::jsonb,?) returning id
        """, result.reading.id,run,type,e.name,e.confidence,e.type,proof.status,json.writeValueAsString(proof.passages),e.key)
    }

    private fun insertClaim(result: CheckedReading, run: Long, fact: Assertion, index: Int): Long {
        val proof = result.proof.getValue(fact.quotes)
        val type = result.types[fact.type]?.takeUnless { it.startsWith("E") }
        val kind = when {
            type?.startsWith("G") == true -> "gebeurtenis"
            type?.startsWith("R") == true -> "relatie"
            fact.type.startsWith("@") && !fact.value.isNullOrBlank() -> "kenmerk"
            fact.type == "Gaat over" -> "onderwerp"
            else -> "voorstel"
        }
        val status = if (proof.status == "volledig" && fact.confidence == "hoog" &&
            fact.modality == "gesteld" && kind != "voorstel") "proef" else "te beoordelen"
        return id("""
            insert into extraction.claim(document_id,run_id,type_id,description,time_text,modality,confidence,
              passages,kind,original_type,value_text,date,proof_status,source_key,status)
            values(?,?,?,?,?,?,?,?::jsonb,?,?,?,?,?,?,?) returning id
        """, result.reading.id,run,type,fact.text,fact.time,fact.modality,fact.confidence,
            json.writeValueAsString(proof.passages),kind,fact.type,fact.value,exactDate(fact.time),
            proof.status,"f$index",status)
    }

    private fun insertStory(result: CheckedReading, run: Long, story: Story) {
        val proof = result.proof.getValue(story.quotes)
        db.update("""
            insert into extraction.anecdote(document_id,run_id,title,detail,confidence,passages,proof_status)
            values(?,?,?,?,?,?::jsonb,?)
        """, result.reading.id,run,story.title,story.text,story.confidence,json.writeValueAsString(proof.passages),proof.status)
    }

    private fun id(sql: String, vararg args: Any?) = requireNotNull(db.queryForObject(sql, Long::class.java,*args))

    override fun flag(claimId: Long, reason: String) = db.update("""
        update extraction.claim c set status='te beoordelen', reason=?
        where c.id=? and c.status='proef'
          and exists(select from extraction.run r where r.id=c.run_id and r.status='gekozen')
    """, reason, claimId) == 1

    override fun graph(current: Set<Long>): List<GraphFact> {
        val records = db.query("""
            select c.id,c.document_id,c.type_id,c.description,e.id,e.type_id,e.name,p.role,
                e.confidence='hoog' and e.proof_status='volledig' as verified
            from extraction.claim c join extraction.run r on r.id=c.run_id
            join extraction.participant p on p.claim_id=c.id join extraction.entity e on e.id=p.entity_id
            where r.status='gekozen' and c.status='proef' and c.type_id is not null
            order by c.id,p.id
        """) { row, _ ->
            val entity = GraphParticipant(row.getLong(5),row.getString(6).orEmpty(),row.getString(7),row.getString(8))
            val fact = GraphFact(row.getLong(1),row.getLong(2),row.getString(3),row.getString(4), emptyList())
            fact to entity.takeIf { row.getBoolean(9) && it.typeId.isNotBlank() }
        }
        return records.groupBy({ it.first }, { it.second }).mapNotNull { (claim, participants) ->
            val verified = participants.filterNotNull()
            if (claim.documentId !in current || verified.isEmpty()) return@mapNotNull null
            claim.copy(
                participants = verified,
                participantsComplete = verified.size == participants.size
            )
        }
    }

    override fun search(query: String, current: List<Long>, limit: Int): List<ReadingHit> {
        if (current.isEmpty()) return emptyList()
        return JdbcClient.create(db).sql("""
            with findings as (
                select document_id,run_id,id as claim_id,description,kind,confidence,status,passages,reason,proof_status,modality
                from extraction.claim
                union all
                select document_id,run_id,claim_id,title||' · '||detail,'anekdote',confidence,'verhaal',passages,null,proof_status,null
                from extraction.anecdote
            )
            select f.document_id,f.claim_id,f.description,f.kind,f.confidence,f.status,f.passages::text,
                   f.reason,f.proof_status,f.modality
            from findings f join extraction.run r on r.id=f.run_id
            where r.status='gekozen' and f.document_id in (:ids) and (
              public.hkh_contains(f.description, :q) or exists (
                select 1 from extraction.participant p join extraction.entity e on e.id=p.entity_id
                where p.claim_id=f.claim_id and public.hkh_contains(e.name, :q)
              ))
            order by f.document_id desc,f.claim_id limit :n
        """).param("n",limit).param("ids",current).param("q",query).query(ReadingHit::class.java).list().requireNoNulls()
    }
}
