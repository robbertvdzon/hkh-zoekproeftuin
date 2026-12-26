package nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.Inspection
import nl.vdzon.hkh.zoekproeftuin.source.PublicSources
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import tools.jackson.databind.ObjectMapper

/** Lokale leesweergaven. Ruwe berichten worden pas geladen als de gebruiker erom vraagt. */
@Repository
internal class JdbcInspection(private val db: JdbcTemplate, private val json: ObjectMapper, private val sources: PublicSources) : Inspection {
    override fun types() = rows("select * from ontology.ontology_counts order by name")
    override fun growth() = rows("select * from ontology.ontology_growth order by position")
    override fun invalid() = rows("select * from ontology.ontology_invalid order by call_id,item")
    override fun decisions() = rows("select * from ontology.ontology_change order by id desc")
    override fun calls() = rows("""
        select c.id,c.model,c.status,c.query_id,c.position,c.duration_ms,c.cost,
            case when model like '%terra' and r.batch_review then 'Groep t/m positie ' || c.position
                 when model like '%terra' then q.source_id end source_id
        from ontology.ontology_call c join ontology.ontology_queue q using(position) cross join ontology.ontology_run r order by c.id desc
    """)
    override fun call(id: Long) = rows("select * from ontology.ontology_call where id=?",id)
    override fun evidence(id: Long): List<tools.jackson.databind.node.ObjectNode> {
        val hits = rows("""
            select e.*,c.query_id from ontology.ontology_evidence e left join ontology.ontology_call c on c.id=e.call_id
            where e.effective_id=? or e.type_id=? order by e.id desc
        """,id,id)
        val titles = sources.titles(hits.map { it.path("source_id").asString() }.toSet())
        return hits.map { hit ->
            val row = hit as tools.jackson.databind.node.ObjectNode
            row.put("title",titles[hit.path("source_id").asString()].orEmpty())
            row
        }
    }

    private fun rows(sql: String, vararg args: Any) =
        db.query("select row_to_json(result_row)::text from ($sql) result_row", { row,_ ->
            json.readTree(row.getString(1))
        }, *args)
}
