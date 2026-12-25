package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import tools.jackson.databind.ObjectMapper

/** Lokale leesweergaven. Ruwe berichten worden pas geladen als de gebruiker erom vraagt. */
@Repository
internal class Inspection(private val db: JdbcTemplate, private val json: ObjectMapper) {
    fun types() = rows("select * from ontology_counts order by name")
    fun growth() = rows("select * from ontology_growth order by position")
    fun decisions() = rows("select * from ontology_change order by id desc")
    fun calls() = rows("""
        select c.id,c.model,c.status,c.query_id,c.position,c.duration_ms,c.cost,
            case when model like '%terra' then q.source_id end source_id
        from ontology_call c join ontology_queue q using(position) order by c.id desc limit 25
    """)
    fun call(id: Long) = rows("select * from ontology_call where id=?",id)
    fun evidence(id: Long) = rows("""
        select e.*,s.title,c.query_id from ontology_evidence e join source_record s on s.id=e.source_id
        join ontology_call c on c.id=e.call_id where e.effective_id=? or e.type_id=? order by e.id desc
    """,id,id)

    private fun rows(sql: String, vararg args: Any) =
        db.query("select row_to_json(item)::text from ($sql) item", { row,_ ->
            json.readTree(row.getString(1))
        }, *args)
}
