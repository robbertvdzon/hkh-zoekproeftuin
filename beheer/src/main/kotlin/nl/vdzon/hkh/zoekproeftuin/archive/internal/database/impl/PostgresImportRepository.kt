package nl.vdzon.hkh.zoekproeftuin.archive.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.ImportRepository
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.model.*
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
internal class PostgresImportRepository(private val db: JdbcTemplate) : ImportRepository {
    override fun revisions() = db.query("select id,version,stamp,selection from archive.archive_document") { row, _ ->
        row.getString(1) to Revision(row.getString(2), row.getString(3), row.getString(4))
    }.toMap()

    override fun replace(sources: List<Snapshot>) {
        db.batchUpdate("delete from archive.archive_document where id=?", sources.map { arrayOf<Any>(it.document.id) })
        documents(sources)
        entities(sources)
        facts(sources)
        proofs(sources)
    }

    private fun documents(sources: List<Snapshot>) {
        db.batchUpdate("""
            insert into archive.archive_document
              (id,collection,number,version,header,body,metadata,model,selection,status,notes,stamp)
            values (?,?,?,?,?,?,?::jsonb,?,?,?,?,?)
        """.trimIndent(), sources.map { source ->
            with(source.document) {
                arrayOf<Any>(id, collection, number, version, header, body, metadata, model,
                    source.revision.selection, status, notes, source.revision.stamp)
            }
        })
    }

    private fun entities(sources: List<Snapshot>) {
        db.batchUpdate("""
            insert into archive.archive_entity(document,local_id,ordinal,type,name,confidence,reason)
            values (?,?,?,?,?,?,?)
        """.trimIndent(), sources.flatMap { source ->
            source.entities.mapIndexed { index, e ->
                arrayOf<Any>(source.document.id, e.id, index, e.type, e.name, e.confidence, e.reason)
            }
        })
    }

    private fun facts(sources: List<Snapshot>) {
        db.batchUpdate("""
            insert into archive.archive_fact(document,idx,subject,predicate,target,literal,dating,confidence,reason)
            values (?,?,?,?,?,?,?,?,?)
        """.trimIndent(), sources.flatMap { source ->
            source.facts.map { f ->
                arrayOf<Any?>(source.document.id, f.idx, f.subject, f.predicate, f.target,
                    f.literal, f.dating, f.confidence, f.reason)
            }
        })
    }

    private fun proofs(sources: List<Snapshot>) {
        db.batchUpdate("""
            insert into archive.archive_evidence(document,owner,seq,fragment,quote,start_at,end_at)
            values (?,?,?,?,?,?,?)
        """.trimIndent(), sources.flatMap { source ->
            source.evidence.map { p ->
                arrayOf<Any>(source.document.id, p.owner, p.seq, p.fragment, p.quote, p.start, p.end)
            }
        })
    }
}
