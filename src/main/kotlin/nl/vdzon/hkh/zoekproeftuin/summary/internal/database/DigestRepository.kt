package nl.vdzon.hkh.zoekproeftuin.summary.internal.database

import nl.vdzon.hkh.zoekproeftuin.summary.model.*

internal interface DigestRepository {
    fun save(input: DigestInput)
    fun search(query: String, current: List<Long>): List<Digest>
}
