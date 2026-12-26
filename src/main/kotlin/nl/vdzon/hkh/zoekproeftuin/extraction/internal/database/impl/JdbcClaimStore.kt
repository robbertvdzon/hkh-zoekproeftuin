package nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ClaimStore
import nl.vdzon.hkh.zoekproeftuin.extraction.model.Claim
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
internal class JdbcClaimStore(private val jdbc: JdbcTemplate) : ClaimStore {
    override fun exists(source: String, method: String, version: String) = jdbc.queryForObject(
        "SELECT EXISTS(SELECT FROM extraction.extraction_run WHERE source_id=? AND method=? AND version=?)",
        Boolean::class.java, source, method, version,
    ) == true

    /** Nieuwe regels of een ander modelantwoord vragen een andere versie. */
    @org.springframework.transaction.annotation.Transactional
    override fun save(source: String, method: String, version: String, response: String, claims: List<Claim>) {
        val inserted = jdbc.update("""
            INSERT INTO extraction.extraction_run(source_id,method,version,response)
            VALUES (?,?,?,?::jsonb) ON CONFLICT DO NOTHING
        """, source, method, version, response)
        val runId = jdbc.queryForObject("""
            SELECT id FROM extraction.extraction_run
            WHERE source_id=? AND method=? AND version=? AND response=?::jsonb
        """, Long::class.java, source, method, version, response)
        if (inserted == 0 || claims.isEmpty()) return
        jdbc.batchUpdate(INSERT, claims.mapIndexed { i, claim ->
            arrayOf(runId, i, claim.subject, claim.predicate, claim.objectValue, claim.year,
                claim.certainty, claim.evidence, claim.fieldIndex, claim.startOffset, claim.status, claim.reason)
        })
    }

    private companion object {
        const val INSERT = """
            INSERT INTO extraction.claim(run_id,ordinal,subject,predicate,object_value,year,certainty,
                              evidence,field_index,start_offset,status,reason)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
        """
    }
}
