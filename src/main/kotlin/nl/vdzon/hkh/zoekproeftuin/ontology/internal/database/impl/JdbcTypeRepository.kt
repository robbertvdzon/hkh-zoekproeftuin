package nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.TypeRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.FieldHit
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Hit
import nl.vdzon.hkh.zoekproeftuin.ontology.model.ArchiveType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

/** Typen voor de volgende modelaanvraag en onderbouwing per bron. */
@Repository
internal class JdbcTypeRepository(private val db: JdbcTemplate) : TypeRepository {
    override fun types(): List<ArchiveType> = db.query("""
        select id,kind,name,parent,aliases,definition,status,sources,direction,reverse_terms
        from ontology.ontology_counts where status in ('ACTIVE','NEW') order by id
    """) { row, _ ->
        ArchiveType(
            id = row.getLong("id"),
            kind = row.getString("kind"),
            name = row.getString("name"),
            parent = row.getObject("parent", Long::class.javaObjectType),
            aliases = (row.getArray("aliases").array as Array<*>).filterIsInstance<String>(),
            definition = row.getString("definition"),
            status = row.getString("status"),
            sources = row.getLong("sources"),
            direction = row.getString("direction"),
            inverse = (row.getArray("reverse_terms").array as Array<*>).filterIsInstance<String>()
        )
    }

    override fun saveFields(sourceId: String, hits: List<FieldHit>) {
        for (hit in hits) {
            val inserted = db.update("""
                insert into ontology.ontology_field_hit(source_id,field,value,type_id)
                select ?,?,?,id from ontology.ontology_type where kind=? and origin is null
                and (name=? or exists(select from unnest(aliases) a where lower(a)=lower(?)))
            """, sourceId, hit.field, hit.value, hit.kind, hit.name, hit.name)
            check(inserted == 1)
        }
    }

    override fun invalid(callId: Long, item: Int, reason: String) {
        db.update("insert into ontology.ontology_invalid values (?,?,?)", callId, item, reason)
    }

    override fun saveEvidence(callId: Long, sourceId: String, typeId: Long, hit: Hit) {
        db.update("""
            insert into ontology.ontology_hit(source_id,type_id,term,evidence,proposed_alias,call_id,reversed)
            values (?,?,?,?,?,?,?) on conflict do nothing
        """, sourceId, typeId, hit.term, hit.quote, hit.alias, callId, hit.reversed)
    }

    /** Een eerder samengevoegde naam verwijst naar het behouden type. */
    override fun existingId(kind: String, name: String): Long? = db.query("""
        select id,merged_into,status from ontology.ontology_type where kind=? and lower(name)=lower(?)
    """, { row, _ ->
        when (row.getString("status")) {
            "NEW" -> row.getLong("id")
            "MERGED" -> row.getLong("merged_into")
            else -> throw IllegalArgumentException("beoordeeld")
        }
    }, kind, name).singleOrNull()

    override fun propose(call: Long, hit: Hit): Long = db.queryForObject("""
        insert into ontology.ontology_type(kind,name,parent,definition,status,origin,direction)
        values(?,?,?,?,'NEW',?,?) returning id
    """, Long::class.java, hit.kind, hit.name, hit.parent, hit.definition, call, hit.direction)!!
}
