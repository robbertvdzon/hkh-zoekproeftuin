package nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ClaimReader
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.model.ClaimRow
import nl.vdzon.hkh.zoekproeftuin.extraction.model.Claim
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
internal class JdbcClaimReader(private val jdbc: JdbcTemplate) : ClaimReader {
    private val log = LoggerFactory.getLogger(javaClass)

    /** Zoek letterlijk, ook als de invoer een procentteken bevat. Lees steeds één extra rij. */
    @Transactional(readOnly = true)
    override fun find(text: String, state: String, method: String, offset: Int): List<ClaimRow> {
        log.debug("sql={}", SEARCH.trim().lines().joinToString(" ") { it.trim() })
        return jdbc.query(SEARCH, { row, _ ->
            val claim = Claim(row.getString("subject"), row.getString("predicate"),
                row.getString("object_value"), row.getObject("year") as Int?, row.getString("certainty"),
                row.getString("evidence"), row.getObject("field_index") as Int?, row.getObject("start_offset") as Int?,
                row.getString("status"), row.getString("reason"))
            ClaimRow(row.getLong("id"), row.getString("source_id"), row.getString("method"),
                row.getString("version"), claim)
        }, state, state, method, method, text, offset)
    }

    private companion object {
        const val SEARCH = """
            SELECT c.*, r.source_id, r.method, r.version
            FROM extraction.claim c JOIN extraction.extraction_run r ON c.run_id=r.id
            WHERE (?='' OR c.status=?) AND (?='' OR strpos(r.method || '/' || r.version, ?) > 0)
              AND strpos(lower(concat_ws(' ', r.source_id, c.subject, c.predicate, c.object_value, c.evidence)), lower(?)) > 0
            ORDER BY c.id DESC LIMIT 21 OFFSET ?
        """
    }
}
