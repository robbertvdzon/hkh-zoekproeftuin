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
    override fun evidence(): List<GraphEvidence> {
        val sql = """
        select m.document_id,n.id,n.label,m.claim_id,null::text
        from graph.match m join graph.node n on n.id=m.node_id
        where m.active and m.decision='bevestigd'
        union all
        select c.document_id,n.id,n.label,c.claim_id,c.description
        from graph.connection c join graph.node n on n.id in (c.from_node,c.to_node)
        order by 1,4,2
    """
        return db.query(sql) { row, _ ->
            GraphEvidence(row.getLong(1), row.getLong(2), row.getString(3), row.getLong(4), row.getString(5))
        }.also { observer?.rows(sql, emptyList(), it) }
    }

    override fun lock() {
        db.execute("lock table graph.match in share row exclusive mode")
    }

    override fun refresh(identities: List<LocalIdentity>) {
        stage(identities)
        db.update("update graph.match set active=false where active")
        activateIdentities()
        proposeNamesakes()
        db.execute("drop table pg_temp.graph_input")
    }

    /** De tijdelijke invoer bestaat alleen binnen deze transactie. */
    private fun stage(identities: List<LocalIdentity>) {
        db.execute("""
            create temporary table graph_input (
                entity_id bigint primary key, document_id bigint, claim_id bigint, type_id text, label text
            ) on commit drop
        """)
        db.batchUpdate("insert into pg_temp.graph_input values (?,?,?,?,?)", identities.map {
            arrayOf(it.entityId, it.documentId, it.claimId, it.typeId, it.name)
        })
    }

    private fun activateIdentities() {
        db.update("""
            insert into graph.node(id,type_id,label)
            select entity_id,type_id,label from pg_temp.graph_input
            on conflict(id) do nothing
        """)
        db.update("""
            insert into graph.match(entity_id,node_id,document_id,claim_id,decision,reason,confidence,decided_by)
            select entity_id,entity_id,document_id,claim_id,'bevestigd',
                   'Eigen knoop voor deze lokale entiteit','hoog','lokaal'
            from pg_temp.graph_input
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
              select m.*, min(m.node_id) over (partition by n.type_id, public.hkh_spelling(trim(n.label))) as anchor
              from graph.match m join graph.node n on n.id=m.node_id
              where m.active and m.decision='bevestigd'
            )
            insert into graph.match(entity_id,node_id,document_id,claim_id,decision,reason,confidence,decided_by)
            select a.entity_id,a.anchor,a.document_id,a.claim_id,'kandidaat',
                   'Zelfde genormaliseerde naam en type in een andere bron. Controleer de identiteit.','laag','naam'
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
            select n.id,n.type_id,n.label from graph.node n
            where exists (select 1 from graph.match m where m.node_id=n.id and m.active and m.decision='bevestigd')
              and strpos(regexp_replace(lower(n.label),'[^[:alnum:]]','','g'),?) > 0
            order by (regexp_replace(lower(n.label),'[^[:alnum:]]','','g')=?) desc,n.label,n.id
            limit ? offset ?
        """, { row, _ -> row.node() }, text, text, query.limit, query.offset)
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
        return GraphView(node, sources, links(nodeId), candidates(nodeId))
    }

    private fun links(nodeId: Long) = db.query("""
        select c.claim_id,c.document_id,c.type_id,c.description,
               a.id,a.type_id,a.label,b.id,b.type_id,b.label,c.directed
        from graph.connection c
        join graph.node a on a.id=c.from_node join graph.node b on b.id=c.to_node
        where c.from_node=? or c.to_node=? order by c.claim_id
    """, { r, _ ->
        GraphLink(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4),r.node(5),r.node(8),r.getBoolean(11))
    }, nodeId, nodeId)

    private fun candidates(nodeId: Long) = db.query("""
        select m.id,m.entity_id,m.document_id,n.id,n.type_id,n.label,m.reason
        from graph.match m join graph.node n on n.id=m.node_id
        where m.active and m.decision='kandidaat' and (m.node_id=? or m.entity_id=?)
        order by m.id
    """, { r, _ ->
        GraphCandidate(r.getLong(1),r.getLong(2),r.getLong(3),r.node(4),r.getString(7))
    }, nodeId, nodeId)
}
