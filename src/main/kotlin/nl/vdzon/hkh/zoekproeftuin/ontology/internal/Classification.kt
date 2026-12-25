package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

internal data class EntityType(
    val id: Long, val name: String, val parent: Long?, val aliases: List<String>,
    val definition: String, val status: String, val sources: Long
)
internal data class Findings(val hits: List<Hit>)
internal data class Hit(
    val id: Long?, val term: String, val quote: String, val alias: String? = null,
    val name: String? = null, val parent: Long? = null, val definition: String? = null
) {
    fun verify(text: String) {
        require(term.isNotBlank() && term.length<=100 && term in quote)
        require(quote.length<=400 && '\n' !in quote && quote in text)
        if (id==null) {
            require(alias==null && validLabel(name) && !definition.isNullOrBlank() && definition.length<=240)
        } else {
            require(name==null && parent==null && definition==null)
            require(alias==null || (alias==term && validLabel(alias)))
        }
    }
}

internal fun validLabel(value: String?) =
    value!=null && value.trim()==value && Regex("[\\p{L}][\\p{L} '’-]{0,69}").matches(value)

@Component
internal class Classification(private val db: JdbcTemplate, private val json: ObjectMapper) {
    fun types(): List<EntityType> = db.query("""
        select row_to_json(t)::text from ontology_counts t where status in ('ACTIVE','NEW') order by id
    """) { r,_ -> json.readValue(r.getString(1),EntityType::class.java) }

    fun apply(job: Job, content: String) {
        val hits = json.readValue(content,Findings::class.java).hits
        val known = types()
        hits.forEach { hit ->
            hit.verify(requireNotNull(job.text))
            val id = resolve(job.id, hit, known)
            val alias = hit.alias?.takeUnless { known.owner(it)?.id==id }
            if (alias!=null) require(known.any { it.id==id && it.status=="ACTIVE" })
            db.update("""
                insert into ontology_hit(source_id,type_id,term,evidence,proposed_alias,call_id)
                values (?,?,?,?,?,?) on conflict do nothing
            """, job.source,id,hit.term,hit.quote,alias,job.id)
        }
        check(db.update("update ontology_queue set completed=true where position=? and not completed",job.position)==1)
    }

    private fun resolve(call: Long, hit: Hit, known: List<EntityType>): Long {
        if (hit.id!=null) return known.single { it.id==hit.id }.id
        require(hit.parent==null || known.any { it.id==hit.parent && it.status=="ACTIVE" })
        val name = requireNotNull(hit.name)
        known.owner(name)?.let { return it.id }
        // Een verworpen of betwist begrip mag niet stilzwijgend opnieuw meetellen.
        val existing = db.query("""
            select id,merged_into,status from ontology_type where lower(name)=lower(?)
        """, { row,_ ->
            when(row.getString("status")) {
                "NEW" -> row.getLong("id")
                "MERGED" -> row.getLong("merged_into")
                else -> error("Eerder beoordeelde naam vraagt controle")
            }
        },name).singleOrNull()
        if (existing!=null) return existing
        return db.queryForObject("""
            insert into ontology_type(name,parent,definition,status,origin) values(?,?,?,'NEW',?)
            returning id
        """,Long::class.java,name,hit.parent,hit.definition,call)!!
    }
}

internal fun List<EntityType>.owner(name: String) =
    firstOrNull { type -> (type.aliases + type.name).any { it.equals(name,true) } }
