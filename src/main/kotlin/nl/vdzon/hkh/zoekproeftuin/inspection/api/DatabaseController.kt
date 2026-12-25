package nl.vdzon.hkh.zoekproeftuin.inspection.api

import nl.vdzon.hkh.zoekproeftuin.inspection.DatabaseCatalog
import org.slf4j.LoggerFactory
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
internal class DatabaseController(private val catalog: DatabaseCatalog) {
    private val log = LoggerFactory.getLogger(javaClass)

    @GetMapping("/api/inspection/tables")
    fun listTables(): List<TableResponse> {
        val tables = catalog.listTables()
        log.info("stap=tabellen_gevonden aantal={}", tables.size)
        return tables.map { TableResponse(it.schema, it.name) }
    }
}

internal data class TableResponse(val schema: String, val name: String)
