package nl.vdzon.hkh.zoekproeftuin.inspection.internal

import nl.vdzon.hkh.zoekproeftuin.inspection.InspectionSnapshot
import nl.vdzon.hkh.zoekproeftuin.inspection.internal.database.SnapshotRepository
import nl.vdzon.hkh.zoekproeftuin.inspection.model.PageQuery
import org.springframework.stereotype.Service

@Service
@org.springframework.context.annotation.Profile("!trial")
internal class SnapshotService(private val repository: SnapshotRepository) : InspectionSnapshot {
    override fun catalog() = repository.catalog()
    override fun search(query: PageQuery) = repository.search(query)
}
