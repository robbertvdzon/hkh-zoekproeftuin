package nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ReadingRepository
import nl.vdzon.hkh.zoekproeftuin.extraction.model.ArticleReading
import nl.vdzon.hkh.zoekproeftuin.extraction.model.Claim
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import tools.jackson.databind.ObjectMapper

@Repository
internal class PostgresReadingRepository(private val db: JdbcTemplate, private val json: ObjectMapper) : ReadingRepository {
    private val reader = RowMapper { row, _ ->
        ArticleReading(
            row.getLong("version_id"), row.getString("summary"),
            json.readValue(row.getString("proposals"), Array<Claim>::class.java).toList(),
            row.getString("model"), row.getObject("input_tokens") as Long?,
            row.getObject("output_tokens") as Long?, row.getObject("reused_from") as Long?
        )
    }

    override fun read(version: Long) = db.query(
        "SELECT * FROM extraction.article_reading WHERE version_id=?", reader, version
    ).singleOrNull()

    override fun original(input: String, model: String, prompt: String) = db.query("""
        SELECT * FROM extraction.article_reading
        WHERE input_hash=? AND model=? AND prompt_hash=? AND reused_from IS NULL
        ORDER BY version_id LIMIT 1
    """, reader, input, model, prompt).singleOrNull()

    override fun search(text: String) = db.query("""
        SELECT * FROM extraction.article_reading WHERE strpos(lower(summary), lower(?)) > 0
        ORDER BY version_id DESC LIMIT 50
    """, reader, text)

    override fun save(reading: ArticleReading, input: String, prompt: String): ArticleReading = with(reading) {
        db.update("""
            INSERT INTO extraction.article_reading
                (version_id, input_hash, model, prompt_hash, summary, proposals, input_tokens, output_tokens, reused_from)
            VALUES (?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?) ON CONFLICT (version_id) DO NOTHING
        """, version, input, model, prompt, summary, json.writeValueAsString(proposals),
            inputTokens, outputTokens, reusedFrom)
        checkNotNull(read(version))
    }
}
