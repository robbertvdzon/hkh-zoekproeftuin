package nl.vdzon.hkh.zoekproeftuin.source.internal

import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.PublicDocumentRepository
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service

@Service
@Profile("trial")
internal class LocalTrialSources(private val documents: PublicDocumentRepository) : TrialSources {
    override fun currentIds(): List<Long> = listOf(
        "archief", "artikelen", "beeldbank", "bidprent", "library", "objecten", "transcripties"
    ).flatMap(::current)

    override fun current(collection: String) = documents.current(collection)
    override fun subjects(name: String, person: Boolean, viaPartner: Boolean) =
        documents.subjects(name, person, viaPartner)
    override fun currentById(ids: Collection<Long>) = documents.currentById(ids)
    override fun findCurrent(id: Long) = documents.findCurrent(id)
    override fun find(id: Long) = documents.find(id)
    override fun search(query: String, offset: Int) = documents.search(query, offset)
}
