package nl.vdzon.hkh.zoekproeftuin.graph.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.graph.model.GraphEvidence
import nl.vdzon.hkh.zoekproeftuin.inspection.QueryObserver
import org.springframework.jdbc.core.JdbcTemplate

internal class GraphRows(private val db: JdbcTemplate, private val observer: QueryObserver? = null) {
    fun evidence(): List<GraphEvidence> {
        val sql = """
        select m.document_id,n.id,n.label,m.claim_id,null::text,n.type_id,null::text,null::text,
               m.entity_id in (select entity_id from graph.match where active and decision='afgewezen')
               or m.node_id in (select node_id from graph.match where active and decision='afgewezen')
        from graph.match m join graph.node n on n.id=m.node_id
        where m.active and m.decision='bevestigd'
        union all
        select c.document_id,n.id,n.label,c.claim_id,c.description,n.type_id,c.type_id,
               case when c.type_id='R027' and n.id=c.from_node and target.type_id='E365'
                    then lower(trim(target.label)) end,false
        from graph.connection c join graph.node n on n.id in (c.from_node,c.to_node)
        join graph.node target on target.id=c.to_node
        union all
        select f.document_id,n.id,n.label,f.claim_id,f.description,n.type_id,f.type_id,null::text,false
        from graph.fact f join graph.node n on n.id=f.node_id
        order by 1,4,2
    """
        return db.query(sql) { row, _ ->
            GraphEvidence(row.getLong(1), row.getLong(2), row.getString(3), row.getLong(4), row.getString(5), row.getString(6),
                row.getString(7), row.getString(8), row.getBoolean(9))
        }.also { observer?.rows(sql, emptyList(), it) }
    }
}
