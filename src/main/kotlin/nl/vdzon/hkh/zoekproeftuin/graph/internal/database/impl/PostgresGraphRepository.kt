package nl.vdzon.hkh.zoekproeftuin.graph.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.graph.internal.database.GraphRepository
import nl.vdzon.hkh.zoekproeftuin.graph.internal.database.model.*
import nl.vdzon.hkh.zoekproeftuin.graph.model.*
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet

@Repository
@Profile("trial")
internal class PostgresGraphRepository(
    private val db: JdbcTemplate,
    private val observer: nl.vdzon.hkh.zoekproeftuin.inspection.QueryObserver? = null
) : GraphRepository {
    override fun evidenceFor(documentId: Long) = GraphRows(db, observer).evidence(documentId)
    override fun evidence() = GraphRows(db, observer).evidence()

    override fun lock() {
        db.execute("lock table graph.match in share row exclusive mode")
    }

    override fun refresh(identities: List<LocalIdentity>) {
        stage(identities)
        db.update("update graph.match set active=false where active")
        resolveLocations()
        activateIdentities()
        proposeNamesakes()
        db.execute("drop table pg_temp.graph_input")
    }

    /** De tijdelijke invoer bestaat alleen binnen deze transactie. */
    private fun stage(identities: List<LocalIdentity>) {
        db.execute("""
            create temporary table graph_input (
                entity_id bigint primary key, document_id bigint, claim_id bigint, type_id text, label text, search_name text,
                location text, target bigint
            ) on commit drop
        """)
        db.batchUpdate("insert into pg_temp.graph_input values (?,?,?,?,?,?,?,null)", identities.map {
            arrayOf(it.entityId, it.documentId, it.claimId, it.typeId, it.name, nl.vdzon.hkh.zoekproeftuin.graph.internal.searchName(it.typeId, it.name), it.location)
        })
    }

    /** Kies de oudste vermelding met dezelfde locatie. Nooit via een tussenpersoon.
     * Sla de hele naamgroep over bij redactionele keuzes of dubbele rollen in één bron. */
    private fun resolveLocations() {
        db.execute("analyze pg_temp.graph_input")
        db.update("""
            with manual as (
                select entity_id as id from graph.match where superseded_at is null and decided_by='redacteur'
                union
                select node_id from graph.match where superseded_at is null and decided_by='redacteur'
            ), candidates as (
                select i.*, lower(trim(i.label)) as exact_name, manual.id as reviewed
                from pg_temp.graph_input i left join manual on manual.id=i.entity_id
                where i.type_id in ('E553','E368','E558','E040')
            ), eligible as (
                select type_id,exact_name from candidates group by type_id,exact_name
                having count(distinct document_id)=count(*) and count(reviewed)=0
            ), anchors as (
                select type_id,exact_name,location,min(entity_id) as anchor
                from candidates join eligible using(type_id,exact_name)
                where location is not null group by type_id,exact_name,location having count(*)>1
            )
            update pg_temp.graph_input i set target=a.anchor
            from anchors a
            where i.type_id=a.type_id and lower(trim(i.label))=a.exact_name
              and i.location=a.location and i.entity_id<>a.anchor
        """)
        // Verval bij gewijzigde of verdwenen bronnen. Laat een identieke herbouw geen historie toevoegen.
        db.update("""
            update graph.match m set superseded_at=current_timestamp
            where m.superseded_at is null and (
              (m.decided_by='locatie' and not exists (
                 select 1 from pg_temp.graph_input i where i.entity_id=m.entity_id and i.target=m.node_id))
              or (m.decided_by in ('lokaal','naam') and exists (
                 select 1 from pg_temp.graph_input i where i.entity_id=m.entity_id and i.target is not null))
            )
        """)
    }

    private fun activateIdentities() {
        db.update("""
            insert into graph.node(id,type_id,label)
            select entity_id,type_id,label from pg_temp.graph_input
            on conflict(id) do nothing
        """)
        db.update("""
            insert into graph.match(entity_id,node_id,document_id,claim_id,decision,reason,confidence,decided_by)
            select entity_id,target,document_id,claim_id,'bevestigd',
                   'Automatisch via gelijk type, exacte naam en overeenkomstige locatievelden','hoog','locatie'
            from pg_temp.graph_input where target is not null
            on conflict do nothing
        """)
        db.update("""
            insert into graph.match(entity_id,node_id,document_id,claim_id,decision,reason,confidence,decided_by)
            select entity_id,entity_id,document_id,claim_id,'bevestigd',
                   'Eigen knoop voor deze lokale entiteit','hoog','lokaal'
            from pg_temp.graph_input where target is null
            on conflict do nothing
        """)
        db.update("""
            update graph.match m set active=true, claim_id=i.claim_id
            from pg_temp.graph_input i
            where m.entity_id=i.entity_id and m.superseded_at is null and m.decision<>'kandidaat'
        """)
    }

    /** Hoogstens één suggestie per entiteit, ook bij honderden gelijknamige vermeldingen. */
    private fun proposeNamesakes() {
        db.update("""
            with anchors as (
              select m.*, min(m.node_id) over (partition by i.type_id, public.hkh_spelling(i.search_name)) as anchor
              from graph.match m join pg_temp.graph_input i on i.entity_id=m.entity_id
              where m.active and m.decision='bevestigd'
            )
            insert into graph.match(entity_id,node_id,document_id,claim_id,decision,reason,confidence,decided_by)
            select a.entity_id,a.anchor,a.document_id,a.claim_id,'kandidaat',
                   'Zelfde zoeknaam en type in een andere bron. Controleer plaats, periode en identiteit.','laag','naam'
            from anchors a
            where a.node_id<>a.anchor and a.decided_by='lokaal'
              and not exists (
                select 1 from graph.match m where m.node_id=a.anchor and m.document_id=a.document_id
                  and m.active and m.decision='bevestigd'
              )
            on conflict (entity_id,node_id) where superseded_at is null
            do update set active=true,claim_id=excluded.claim_id where graph.match.decision='kandidaat'
        """)
    }

    override fun assignments(): Map<Long, Long> =
        db.query("select entity_id,node_id from graph.match where active and decision='bevestigd'") { row, _ ->
            row.getLong(1) to row.getLong(2)
        }.toMap()

    override fun decide(matchId: Long, decision: GraphDecision): Boolean {
        val candidate = db.query("""
            select entity_id from graph.match where id=? and active and decision='kandidaat'
        """, { row, _ -> row.getLong(1) }, matchId).singleOrNull() ?: return false
        db.update("""
            update graph.match set active=false, superseded_at=current_timestamp
            where id=? or (entity_id=? and active and decision='bevestigd' and ?='bevestigd')
        """, matchId, candidate, decision.decision)
        db.update("""
            insert into graph.match(entity_id,node_id,document_id,claim_id,decision,reason,confidence,decided_by)
            select entity_id,node_id,document_id,claim_id,?,?,'hoog','redacteur'
            from graph.match where id=?
        """, decision.decision, decision.reason.trim(), matchId)
        return true
    }

    override fun replaceFacts(rows: List<FactRow>) {
        db.update("delete from graph.fact")
        db.batchUpdate("""
            insert into graph.fact(claim_id,document_id,type_id,description,node_id)
            values (?,?,?,?,?)
        """, rows.map { arrayOf(it.claimId, it.documentId, it.typeId, it.description, it.nodeId) })
    }

    override fun replaceConnections(rows: List<ConnectionRow>): GraphBuild {
        db.update("delete from graph.connection")
        db.batchUpdate("""
            insert into graph.connection(claim_id,document_id,type_id,description,from_node,to_node,directed)
            values (?,?,?,?,?,?,?)
        """, rows.map {
            arrayOf(it.claimId, it.documentId, it.typeId, it.description, it.fromNode, it.toNode, it.directed)
        })
        return db.queryForObject("""
            select count(distinct node_id) filter (where decision='bevestigd'),
                   count(*) filter (where decision='kandidaat')
            from graph.match where active
        """, { row, _ -> GraphBuild(row.getInt(1), rows.size, row.getInt(2)) })!!
    }

    override fun related(documentId: Long) = db.query("""
        select b.document_id, n.id, n.label,
               bool_or(a.decision='bevestigd' and b.decision='bevestigd') as confirmed
        from graph.match a join graph.match b on a.node_id=b.node_id
        join graph.node n on n.id=a.node_id
        where a.document_id=? and b.document_id<>a.document_id and a.active and b.active
          and a.decision in ('bevestigd','kandidaat') and b.decision in ('bevestigd','kandidaat')
          and (a.decision='bevestigd' or b.decision='bevestigd')
        group by b.document_id,n.id,n.label
        order by confirmed desc,b.document_id,n.id limit 50
    """, { row, _ -> RelatedSource(row.getLong(1), row.getLong(2), row.getString(3), row.getBoolean(4)) }, documentId)

    override fun search(query: GraphQuery): List<GraphNode> {
        val text = query.text.lowercase().filter { it.isLetterOrDigit() }
        if (query.text.isNotBlank() && text.isEmpty()) return emptyList()
        return db.query("""
            with active as (
                select n.id, n.type_id, n.label, regexp_replace(lower(n.label),'[^[:alnum:]]','','g') as spelling
                from graph.node n where exists (
                    select 1 from graph.match m where m.node_id=n.id and m.active and m.decision='bevestigd'
                )
            ), direct as (
                select *, 1.0 as similarity, false as approximate from active where strpos(spelling, ?) > 0
            ), page as (
                select * from direct
                union all
                select *, similarity(spelling, ?), true from active
                where not exists (select 1 from direct) and length(?) >= 6 and similarity(spelling, ?) >= 0.6
            )
            select p.id,p.type_id,p.label,p.approximate,example.description
            from (
                select * from page order by (spelling=?) desc, similarity desc,label,id limit ? offset ?
            ) p
            left join lateral (
                select description from (
                    select claim_id,description from graph.fact where node_id=p.id
                    union all
                    select claim_id,description from graph.connection where from_node=p.id or to_node=p.id
                ) claims order by claim_id limit 1
            ) example on true
            order by (p.spelling=?) desc,p.similarity desc,p.label,p.id
        """, { row, _ -> row.node().copy(example = row.getString(5), approximate = row.getBoolean(4)) },
            text, text, text, text, text, query.limit, query.offset, text)
    }

    private fun ResultSet.node(first: Int = 1) = GraphNode(getLong(first), getString(first + 1), getString(first + 2))

    override fun explore(nodeId: Long): GraphView? {
        val sources = db.query("""
            select entity_id,document_id,claim_id,reason from graph.match
            where node_id=? and active and decision='bevestigd' order by entity_id
        """, { r, _ -> GraphSource(r.getLong(1),r.getLong(2),r.getLong(3),r.getString(4)) }, nodeId)
        if (sources.isEmpty()) return null
        val node = db.queryForObject("select id,type_id,label from graph.node where id=?",
            { row, _ -> row.node() }, nodeId)!!
        return GraphView(node, sources, connections(listOf(nodeId)), candidates(nodeId))
    }

    override fun namesakes(nodeId: Long): List<GraphNode> {
        val nodes = db.query("""
            select n.id,n.type_id,n.label from graph.node n
            where n.type_id=(select type_id from graph.node where id=?)
              and exists (select 1 from graph.match m where m.node_id=n.id and m.active and m.decision='bevestigd')
            order by n.id
        """, { row, _ -> row.node() }, nodeId)
        val focus = nodes.find { it.id == nodeId } ?: return emptyList()
        return nodes.filter { it.searchName == focus.searchName }
    }

    override fun connections(nodeIds: List<Long>) = db.query("""
        select c.claim_id,c.document_id,c.type_id,c.description,
               a.id,a.type_id,a.label,b.id,b.type_id,b.label,c.directed
        from graph.connection c
        join graph.node a on a.id=c.from_node join graph.node b on b.id=c.to_node
        where c.from_node=any(?) or c.to_node=any(?) order by c.claim_id
    """, { r, _ ->
        GraphLink(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4),r.node(5),r.node(8),r.getBoolean(11))
    }, nodeIds.toTypedArray(), nodeIds.toTypedArray())

    private fun candidates(nodeId: Long) = db.query("""
        select m.id,m.entity_id,m.document_id,n.id,n.type_id,n.label,m.reason
        from graph.match m join graph.node n on n.id=m.node_id
        where m.active and m.decision='kandidaat' and (m.node_id=? or m.entity_id=?)
        order by m.id
    """, { r, _ ->
        GraphCandidate(r.getLong(1),r.getLong(2),r.getLong(3),r.node(4),r.getString(7))
    }, nodeId, nodeId)
}
