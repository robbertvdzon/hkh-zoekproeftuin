package nl.vdzon.hkh.zoekproeftuin.archive.internal.database.impl

import java.sql.ResultSet
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.ArchiveRepository
import nl.vdzon.hkh.zoekproeftuin.archive.model.*
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
internal class PostgresArchiveRepository(private val db: JdbcTemplate) : ArchiveRepository {
    override fun inventory() = db.query("""
        select (select count(*) from archive.archive_document), (select count(*) from archive.archive_entity),
               (select count(*) from archive.archive_fact), (select count(*) from archive.archive_evidence)
    """.trimIndent()) { r, _ -> Inventory(r.getLong(1), r.getLong(2), r.getLong(3), r.getLong(4)) }.single()

    override fun document(id: String) = db.query("select * from archive.archive_document where id=?", { r, _ ->
        Document(id, r.getString("collection"), r.getString("number"), r.getString("version"),
            r.getString("model"), r.getString("status"), r.getString("notes"), r.getString("header"),
            r.getString("body"), r.getString("metadata"))
    }, id).singleOrNull()

    override fun evidence(document: String, owner: String) = db.query("""
        select fragment, quote, start_at, end_at from archive.archive_evidence
        where document=? and owner=? order by seq
    """.trimIndent(), { r, _ ->
        Passage(r.getInt(1), r.getString(2), r.getInt(3), r.getInt(4))
    }, document, owner)

    override fun search(query: Search) = db.query("""
        select f.*, d.number,d.collection,d.status,s.name,coalesce(t.name,f.literal,'') as result
        from archive.archive_fact f join archive.archive_document d on d.id=f.document
        join archive.archive_entity s on s.document=f.document and s.local_id=f.subject
        left join archive.archive_entity t on t.document=f.document and t.local_id=f.target
        where (?='' or d.collection=?) and (?='' or f.confidence=?)
          and (?='' or lower(f.predicate)=lower(?))
          and (strpos(lower(concat_ws(' ',d.number,s.name,s.type,f.predicate,t.name,t.type,
                     f.literal,f.dating)),lower(?))>0
               or exists (select 1 from archive.archive_evidence p where p.document=f.document
                  and p.owner='f'||f.idx and strpos(lower(p.quote),lower(?))>0))
        order by f.document, f.idx limit ? offset ?
    """.trimIndent(), { r, _ -> fact(r) }, query.collection, query.collection,
        query.confidence, query.confidence, query.predicate, query.predicate,
        query.text, query.text, query.limit, query.offset)

    override fun nodes(query: Search) = db.query("""
        select n.*,d.number from archive.archive_node n join archive.archive_document d on n.document=d.id
        where (?='' or d.collection=?) and (
          strpos(lower(concat_ws(' ',n.name,n.type,d.number)),lower(?))>0
          or (n.document,n.node) in (select document,origin from archive.archive_edge
             where strpos(lower(predicate),lower(?))>0))
        order by lower(n.name)=lower(?) desc, n.node like 'e/%' desc,n.document,n.node limit ? offset ?
    """.trimIndent(), { r, _ -> node(r) }, query.collection, query.collection, query.text,
        query.text, query.text, query.limit, query.offset)

    override fun vertices(document: String) = db.query("""
        select n.*,d.number from archive.archive_node n join archive.archive_document d on n.document=d.id
        where n.document=? order by n.node
    """.trimIndent(), { r, _ -> node(r) }, document)

    private fun node(r: ResultSet) = Node(r.getString("document"), r.getString("number"),
        r.getString("node"), r.getString("name"), r.getString("type"), r.getString("owner"))

    override fun edges(document: String) = db.query("""
        select e.*,f.reason from archive.archive_edge e join archive.archive_fact f using(document,idx)
        where e.document=? order by e.idx
    """.trimIndent(), { r, _ ->
        Edge(r.getInt("idx"), r.getString("origin"), r.getString("destination"),
            r.getString("predicate"), r.getString("dating"), r.getString("confidence"), r.getString("reason"))
    }, document)
}

internal fun fact(r: ResultSet) = Fact(
    r.getString("document"), r.getString("number"), r.getString("collection"), r.getInt("idx"),
    r.getString("subject"), r.getString("name"), r.getString("predicate"), r.getString("target"),
    r.getString("result"), r.getString("dating"), r.getString("confidence"), r.getString("reason"),
    r.getString("status")
)
