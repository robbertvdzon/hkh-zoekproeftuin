package nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.QualityRepository
import nl.vdzon.hkh.zoekproeftuin.extraction.model.*
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

@Repository
@Profile("trial")
internal class PostgresQuality(private val db: JdbcClient) : QualityRepository {
    private val current = "select id from extraction.run where status='gekozen' and document_id in (:docs)"

    override fun assess(review: Assessment) = db.sql("""
        insert into extraction.assessment(document_id,run_id,claim_id,subject,reviewer,verdict,note,input_snapshot)
        select r.document_id,r.id,cast(:claim as bigint),:subject,:reviewer,:verdict,:note,:input
        from extraction.run r where r.document_id=:doc and r.id=:run and r.status='gekozen'
          and (cast(:claim as bigint) is null or exists (
              select 1 from extraction.claim c where c.run_id=r.id and c.id=:claim))
    """).param("doc",review.documentId).param("run",review.runId).param("claim",review.claimId)
        .param("subject",review.subject).param("reviewer",review.reviewer).param("verdict",review.verdict)
        .param("note",review.note).param("input",review.input).update() == 1

    override fun counts(documents: List<Long>): QualityCounts {
        if (documents.isEmpty()) return QualityCounts(0,0,0,0,0)
        return db.sql("""
            with chosen as ($current)
            select (select count(*) from chosen) readings,
                   (select count(*) from extraction.entity where run_id in (select id from chosen)) entities,
                   (select count(*) from extraction.entity where run_id in (select id from chosen) and type_id is null) untyped,
                   count(*) claims, count(*) filter(where status='te beoordelen') pending,
                   count(*) filter(where proof_status<>'volledig') incomplete
            from extraction.claim where run_id in (select id from chosen)
        """).param("docs", documents).query(QualityCounts::class.java).single()
    }

    private val claims = """
        select id,document_id,description as text,original_type,proof_status as proof,confidence,passages::text,status
        from extraction.claim where run_id in ($current)
    """
    private val entities = """
        select id,document_id,name as text,original_type,proof_status as proof,confidence,passages::text,coalesce(type_id,'zonder type') as status
        from extraction.entity where run_id in ($current)
    """

    override fun list(documents: List<Long>, kind: String, offset: Int): List<CheckItem> {
        if (documents.isEmpty()) return emptyList()
        val sql = when (kind) {
            "all" -> entities
            "entity" -> "$entities and type_id is null"
            "pending" -> "$claims and status='te beoordelen'"
            "claim" -> claims
            else -> error("Onbekende lijst")
        }
        return db.sql("$sql order by id desc limit 20 offset :offset").param("docs", documents)
            .param("offset", offset).query(CheckItem::class.java).list().requireNoNulls()
    }

    override fun claim(documents: List<Long>, id: Long): CheckItem? {
        if (documents.isEmpty()) return null
        return db.sql("$claims and id=:id").param("docs", documents).param("id", id)
            .query(CheckItem::class.java).optional().orElse(null)
    }

    override fun classify(documents: List<Long>, id: Long, change: Correction) = adjust(documents, id, change, """
        update extraction.entity set type_id=:value
        where id=:id and type_id is null and name=:previous and run_id in ($current)
        returning document_id,run_id,id as entity_id,null::bigint as claim_id,original_type as old_value
    """)

    override fun correct(documents: List<Long>, id: Long, change: Correction) = adjust(documents, id, change, """
        update extraction.claim set description=:value,status='te beoordelen',reason=:reason
        where id=:id and description=:previous and run_id in ($current)
        returning document_id,run_id,null::bigint as entity_id,id as claim_id,cast(:previous as text) as old_value
    """)

    private fun adjust(documents: List<Long>, id: Long, change: Correction, statement: String): Boolean {
        if (documents.isEmpty()) return false
        return db.sql("""
            with changed as ($statement)
            insert into extraction.adjustment(document_id,run_id,entity_id,claim_id,previous_value,new_value,reason)
            select document_id,run_id,entity_id,claim_id,old_value,:value,:reason from changed
        """).param("docs", documents).param("id", id).param("previous", change.previous)
            .param("value", change.replacement).param("reason", change.reason).update() == 1
    }
}
