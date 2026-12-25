package nl.vdzon.hkh.zoekproeftuin.extraction.internal

import nl.vdzon.hkh.zoekproeftuin.extraction.Claim
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

internal data class Finding(
    val id: Long, val source: String, val line: Int, val method: String,
    val version: String, val field: String?, val context: String?, val claim: Claim,
)


@Repository
internal class ClaimReader(private val jdbc: JdbcTemplate) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** Zoek letterlijk, ook als de invoer een procentteken bevat. Lees steeds één extra rij. */
    @Transactional(readOnly = true)
    fun find(text: String, state: String, method: String, offset: Int): List<Finding> {
        log.debug("sql={}", SEARCH.trim().lines().joinToString(" ") { it.trim() })
        return jdbc.query(SEARCH, { row, _ ->
            val claim = Claim(row.getString("subject"), row.getString("predicate"),
                row.getString("object_value"), row.getObject("year") as Int?, row.getString("certainty"),
                row.getString("evidence"), row.getObject("field_index") as Int?, row.getObject("start_offset") as Int?,
                row.getString("status"), row.getString("reason"))
            Finding(row.getLong("id"), row.getString("source_id"), row.getInt("line_number"),
                row.getString("method"), row.getString("version"), row.getString("field"),
                row.getString("context"), claim)
        }, state, state, method, method, text, offset)
    }

    private companion object {
        const val SEARCH = """
            SELECT c.*, r.source_id, r.method, r.version, s.line_number,
                   split_part(s.header, chr(9), c.field_index+1) AS field,
                   CASE WHEN c.field_index IS NULL THEN s.document_text
                        ELSE split_part(s.raw_line, chr(9), c.field_index+1) END AS context
            FROM claim c JOIN extraction_run r ON c.run_id=r.id
            JOIN source_record s ON s.id=r.source_id
            WHERE (?='' OR c.status=?) AND (?='' OR strpos(r.method || '/' || r.version, ?) > 0)
              AND strpos(lower(concat_ws(' ', r.source_id, c.subject, c.predicate, c.object_value, c.evidence)), lower(?)) > 0
            ORDER BY c.id DESC LIMIT 21 OFFSET ?
        """
    }
}
