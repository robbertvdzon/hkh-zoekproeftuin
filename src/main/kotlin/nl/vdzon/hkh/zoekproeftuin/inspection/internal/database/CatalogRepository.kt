package nl.vdzon.hkh.zoekproeftuin.inspection.internal.database

import nl.vdzon.hkh.zoekproeftuin.inspection.model.DatabaseTable

internal interface CatalogRepository {
    /** Lees zichtbare tabellen op schema en naam, zonder de inhoud. */
    fun listTables(): List<DatabaseTable>
}
