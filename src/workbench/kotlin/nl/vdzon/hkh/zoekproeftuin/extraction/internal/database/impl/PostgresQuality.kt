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

    override fun usage(documents: List<Long>): List<TypeUsage> {
        if (documents.isEmpty()) return emptyList()
        return db.sql("""
            with chosen as ($current), typed as (
                select type_id,document_id from extraction.entity where run_id in (select id from chosen)
                union all
                select type_id,document_id from extraction.claim where run_id in (select id from chosen)
            )
            select type_id, count(*) as records, count(distinct document_id) as documents
            from typed where type_id is not null group by type_id
        """).param("docs", documents).query(TypeUsage::class.java).list().requireNoNulls()
    }

    override fun examples(documents: List<Long>, type: String, offset: Int): List<TypeExample> {
        if (documents.isEmpty()) return emptyList()
        val rows = if (type.startsWith("E")) {
            "select id, document_id, name as label, confidence from extraction.entity"
        } else {
            "select id, document_id, description as label, confidence from extraction.claim"
        }
        return db.sql("""
            $rows where run_id in ($current) and type_id = :type
            order by label, id limit 20 offset :offset
        """).param("docs", documents).param("type", type).param("offset", offset)
            .query(TypeExample::class.java).list().requireNoNulls()
    }

    override fun linkedClaims(documents: List<Long>, type: String, name: String, selected: Long): List<EntityClaim> {
        if (documents.isEmpty()) return emptyList()
        return db.sql("""
            select c.id, c.document_id, e.id as entity_id, e.name, c.type_id,
                   c.description, c.status, c.proof_status as proof
            from extraction.entity e
            join extraction.participant p on p.entity_id = e.id
            join extraction.claim c on c.id = p.claim_id and c.run_id = e.run_id
            where e.run_id in ($current) and e.type_id = :type
              and (e.id = :selected or strpos(lower(replace(e.name,' ','')), lower(replace(:name,' ',''))) > 0)
            order by (e.id = :selected) desc, c.type_id, c.id, e.id
            limit 101
        """).param("docs", documents).param("type", type).param("name", name).param("selected", selected)
            .query(EntityClaim::class.java).list().requireNoNulls()
    }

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
