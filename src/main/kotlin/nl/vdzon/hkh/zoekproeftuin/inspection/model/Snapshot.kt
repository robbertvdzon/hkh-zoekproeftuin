package nl.vdzon.hkh.zoekproeftuin.inspection.model

data class Snapshot(val createdAt: String, val tables: List<SnapshotTable>)

data class SnapshotTable(
    val name: String,
    val columns: List<String>,
    val references: Map<String, String>
)

data class PageQuery(val table: String, val page: Int, val size: Int, val keys: Map<String, String>)

data class TablePage(val total: Int, val rows: List<List<String?>>)
