package nl.vdzon.hkh.zoekproeftuin.summary.internal

import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.summary.Digests
import nl.vdzon.hkh.zoekproeftuin.summary.internal.database.DigestRepository
import nl.vdzon.hkh.zoekproeftuin.summary.model.DigestInput
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service

@Service
@Profile("trial")
internal class DigestService(private val db: DigestRepository, private val sources: TrialSources) : Digests {
    override fun find(documentId: Long) = db.search("", listOf(documentId)).singleOrNull()
    override fun save(input: DigestInput) = db.save(input)
    override fun search(query: String) = db.search(query, sources.currentIds())
}
