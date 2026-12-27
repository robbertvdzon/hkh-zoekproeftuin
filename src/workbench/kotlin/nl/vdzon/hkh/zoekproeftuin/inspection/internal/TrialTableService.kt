package nl.vdzon.hkh.zoekproeftuin.inspection.internal

import nl.vdzon.hkh.zoekproeftuin.inspection.InspectionSnapshot
import nl.vdzon.hkh.zoekproeftuin.inspection.TableOwner
import nl.vdzon.hkh.zoekproeftuin.inspection.internal.database.TrialCatalogRepository
import nl.vdzon.hkh.zoekproeftuin.inspection.model.*
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional

@Service
@Profile("trial")
internal class TrialTableService(
    private val metadata: TrialCatalogRepository,
    owners: List<TableOwner>
) : InspectionSnapshot {
    private val ownerByTable = owners.flatMap { owner -> owner.tables.map { it to owner } }.toMap()

    // De tabelstructuur blijft gedurende deze applicatiestart gelijk. De rijen lezen we telkens opnieuw.
    private val tables by lazy { metadata.describe(ownerByTable.keys).associateBy { it.name } }

    override fun catalog() = Snapshot(null, tables.values.toList())

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    override fun search(query: PageQuery): TablePage {
        val table = requireNotNull(tables[query.table])
        require(query.page > 0 && query.size in setOf(10, 25, 50, 100))
        require(query.keys.keys.all { it == "id" || it in table.references })
        require(query.keys.values.all { it.isNotBlank() && it.length <= 100 })
        return ownerByTable.getValue(table.name).search(query)
    }
}
