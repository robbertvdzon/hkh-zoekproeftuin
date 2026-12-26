package nl.vdzon.hkh.zoekproeftuin.archive.internal.database.impl

import java.sql.ResultSet
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.DocumentRepository
import nl.vdzon.hkh.zoekproeftuin.archive.model.*
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
internal class PostgresDocumentRepository(private val db: JdbcTemplate) : DocumentRepository {
    override fun documents(query: Search) = db.query("""
        select c.* from archive.archive_catalog c join archive.archive_document d on d.id=c.id
        where (?='' or c.collection=?) and
              (?='' or strpos(lower(concat_ws(' ',d.id,d.number,d.body,d.metadata::text)), lower(?))>0)
        order by c.collection,c.number,c.id limit ? offset ?
    """.trimIndent(), { row, _ -> entry(row) }, query.collection, query.collection,
        query.text, query.text, query.limit, query.offset)

    override fun facts(document: String) = db.query("""
        select f.*, d.number,d.collection,d.status,s.name,coalesce(t.name,f.literal,'') as result
        from archive.archive_fact f join archive.archive_document d on d.id=f.document
        join archive.archive_entity s on s.document=f.document and s.local_id=f.subject
        left join archive.archive_entity t on t.document=f.document and t.local_id=f.target
        where f.document=? order by f.idx
    """.trimIndent(), { row, _ -> fact(row) }, document)

    // Eén stem per naam en type per bron, ook bij meerdere gelijknamige personen.
    override fun related(document: String, offset: Int, limit: Int) = db.query("""
        with names as (
            select distinct type,match_name from archive.archive_named_node where document=?
        ), matches as (
            select n.document,n.type,n.match_name,min(n.name) as label
            from names join archive.archive_named_node n using(type,match_name)
            group by n.document,n.type,n.match_name
        ), weighted as (
            select *,count(*) over(partition by type,match_name) as frequency from matches
        ), suggestions as (
            select document, sum(1.0/frequency) as score,
                   array_agg(type||' · '||label order by frequency,type,label) as reasons
            from weighted where document<>? group by document
            order by score desc,document limit ? offset ?
        )
        select c.*,s.reasons from suggestions s join archive.archive_catalog c on c.id=s.document
        order by s.score desc,c.id
    """.trimIndent(), { row, _ ->
        RelatedDocument(entry(row), (row.getArray("reasons").array as Array<*>).map { it.toString() })
    }, document, document, limit, offset)

    private fun entry(row: ResultSet) = DocumentEntry(
        row.getString("id"), row.getString("collection"), row.getString("number"),
        row.getString("title"), row.getInt("facts")
    )
}
