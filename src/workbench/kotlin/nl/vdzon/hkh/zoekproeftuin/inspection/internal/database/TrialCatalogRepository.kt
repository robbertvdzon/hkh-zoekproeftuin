package nl.vdzon.hkh.zoekproeftuin.inspection.internal.database

import nl.vdzon.hkh.zoekproeftuin.inspection.model.SnapshotTable

internal interface TrialCatalogRepository {
    /** Alleen de structuur. Een meervoudige sleutel verwijst per kolom naar de bijpassende doelsleutel. */
    fun describe(tables: Set<String>): List<SnapshotTable>
}
