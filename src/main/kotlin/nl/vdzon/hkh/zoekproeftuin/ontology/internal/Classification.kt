package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

internal data class ArchiveType(
    val id: Long, val kind: String, val name: String, val parent: Long?, val aliases: List<String>,
    val definition: String, val status: String, val sources: Long,
    val direction: String?, val inverse: List<String>
)

internal data class Hit(
    val id: Long?, val term: String, val quote: String, val alias: String? = null,
    val name: String? = null, val parent: Long? = null, val definition: String? = null,
    val kind: String, val direction: String? = null, val reversed: Boolean = false
) {
    fun verify(text: String) {
        require(kind in setOf("E","G","R")) { "categorie" }
        require(term.isNotBlank() && term.length<=100 && term in quote) { "term" }
        require(quote.length<=400 && '\n' !in quote && quote in text) { "citaat" }
        require(alias==null || (!reversed && alias==term && validLabel(alias))) { "alias" }
        require(!reversed || kind=="R") { "richting" }
        if (id!=null) {
            require(name==null && parent==null && definition==null && direction==null) { "bestaand" }
            return
        }
        require(validLabel(name) && !definition.isNullOrBlank() && definition.length<=240) { "type" }
        require(kind=="E" || parent==null) { "niveau" }
        if (kind=="R") {
            require(direction!=null && direction.split('→','↔').let { parts ->
                parts.size==2 && parts.all { validLabel(it.trim()) }
            }) { "richting" }
        } else require(direction==null) { "richting" }
    }
}

internal fun validLabel(value: String?) =
    value!=null && value.trim()==value && Regex("[\\p{L}][\\p{L} '’-]{0,69}").matches(value)

@Component
internal class Classification(private val db: JdbcTemplate, private val json: ObjectMapper) {
    fun types(): List<ArchiveType> = db.query("""
        select row_to_json(t)::text from (
            select id,kind,name,parent,aliases,definition,status,sources,direction,reverse_terms as inverse
            from ontology_counts where status in ('ACTIVE','NEW') order by id
        ) t
    """) { r,_ -> json.readValue(r.getString(1),ArchiveType::class.java) }

    /** Een fout in één treffer mag de andere categorieën niet wissen. Het antwoord blijft lokaal inspecteerbaar. */
    fun apply(job: Job, content: String) {
        val hits = json.readTree(content).path("hits")
        require(hits.isArray)
        val known = types()
        hits.forEachIndexed { index, node ->
            try {
                val hit = json.treeToValue(node,Hit::class.java)
                save(job,hit,known.filter { it.kind==hit.kind })
            } catch (e: tools.jackson.core.JacksonException) {
                invalid(job,index,"schema")
            } catch (e: IllegalArgumentException) {
                invalid(job,index,e.message?.takeIf { it.matches(Regex("[a-z]+")) } ?: "ongeldig")
            }
        }
        check(db.update("update ontology_queue set completed=true where position=? and not completed",job.position)==1)
    }

    private fun invalid(job: Job,index: Int,reason: String) {
        db.update("insert into ontology_invalid values (?,?,?)",job.id,index+1,reason)
    }

    private fun save(job: Job,hit: Hit,known: List<ArchiveType>) {
        hit.verify(requireNotNull(job.text))
        val id = resolve(job.id,hit,known)
        val type = known.find { it.id==id }
        val inverse = type?.inverse.orEmpty().any { it.equals(hit.term,true) }
        val reversed = inverse || hit.reversed
        val alias = hit.alias?.takeUnless { reversed || known.owner(it)!=null }
        db.update("""
            insert into ontology_hit(source_id,type_id,term,evidence,proposed_alias,call_id,reversed)
            values (?,?,?,?,?,?,?) on conflict do nothing
        """,job.source,id,hit.term,hit.quote,alias,job.id,reversed)
    }

    private fun resolve(call: Long, hit: Hit, known: List<ArchiveType>): Long {
        if (hit.id!=null) {
            require(known.any { it.id==hit.id }) { "id" }
            return hit.id
        }
        require(hit.parent==null || known.any { it.id==hit.parent && it.status=="ACTIVE" && it.parent==null }) { "niveau" }
        val name = requireNotNull(hit.name)
        known.owner(name)?.let { return it.id }
        val existing = db.query("""
            select id,merged_into,status from ontology_type where kind=? and lower(name)=lower(?)
        """, { row,_ ->
            when(row.getString("status")) {
                "NEW" -> row.getLong("id")
                "MERGED" -> row.getLong("merged_into")
                else -> throw IllegalArgumentException("beoordeeld")
            }
        },hit.kind,name).singleOrNull()
        if (existing!=null) return existing
        return db.queryForObject("""
            insert into ontology_type(kind,name,parent,definition,status,origin,direction)
            values(?,?,?,?,'NEW',?,?) returning id
        """,Long::class.java,hit.kind,name,hit.parent,hit.definition,call,hit.direction)!!
    }
}

internal fun List<ArchiveType>.owner(name: String) =
    firstOrNull { type -> (type.aliases + type.name).any { it.equals(name,true) } }
