package nl.vdzon.hkh.zoekproeftuin.graph.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.graph.GraphIndex
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component

@Component
internal class PublishedGraph(private val db: JdbcTemplate) : GraphIndex {
    override fun evidenceFor(documentId: Long) = GraphRows(db).evidence(documentId)
    override fun evidence() = GraphRows(db).evidence()
}
