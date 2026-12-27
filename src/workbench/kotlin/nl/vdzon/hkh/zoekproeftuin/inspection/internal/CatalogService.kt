package nl.vdzon.hkh.zoekproeftuin.inspection.internal

import nl.vdzon.hkh.zoekproeftuin.inspection.DatabaseCatalog
import nl.vdzon.hkh.zoekproeftuin.inspection.internal.database.CatalogRepository
import org.springframework.stereotype.Service

@Service
internal class CatalogService(private val repository: CatalogRepository) : DatabaseCatalog {
    override fun listTables() = repository.listTables()
}
