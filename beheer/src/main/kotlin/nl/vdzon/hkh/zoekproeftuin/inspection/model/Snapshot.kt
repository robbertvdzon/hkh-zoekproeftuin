package nl.vdzon.hkh.zoekproeftuin.inspection.model

/** Een ontbrekend aanmaaktijdstip duidt actuele rijen uit de proefdatabase aan. */
data class Snapshot(val createdAt: String?, val tables: List<SnapshotTable>)

data class SnapshotTable(
    val name: String,
    val columns: List<String>,
    val references: Map<String, String>
)

data class PageQuery(val table: String, val page: Int, val size: Int, val keys: Map<String, String>) {
    val offset: Long get() = (page - 1L) * size
}

data class TablePage(val total: Int, val rows: List<List<String?>>)
