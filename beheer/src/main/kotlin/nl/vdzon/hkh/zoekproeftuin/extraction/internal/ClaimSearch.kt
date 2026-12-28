package nl.vdzon.hkh.zoekproeftuin.extraction.internal

import nl.vdzon.hkh.zoekproeftuin.extraction.Claims
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ClaimReader
import nl.vdzon.hkh.zoekproeftuin.extraction.model.*
import nl.vdzon.hkh.zoekproeftuin.extraction.model.Finding
import nl.vdzon.hkh.zoekproeftuin.source.PublicSources
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
internal class ClaimSearch(private val reader: ClaimReader, private val sources: PublicSources) : Claims {
    @Transactional(readOnly = true)
    override fun search(query: ClaimQuery): List<Finding> {
        require(query.offset >= 0)
        val rows = reader.find(query.text, query.state, query.method, query.offset)
        val contexts = sources.contexts(rows.map { it.source }.toSet())
        return rows.map { row ->
            val source = contexts.getValue(row.source)
            val index = row.claim.fieldIndex
            Finding(row.id, row.source, source.line, row.method, row.version,
                index?.let { source.labels.getOrNull(it) },
                if (index == null) source.text else source.fields[index], row.claim)
        }
    }
}
