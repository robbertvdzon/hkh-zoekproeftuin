package nl.vdzon.hkh.zoekproeftuin.archive.internal.database.model

import nl.vdzon.hkh.zoekproeftuin.archive.model.Document

internal data class Revision(val version: String, val stamp: String, val selection: String)
internal data class Snapshot(
    val document: Document, val revision: Revision, val entities: List<EntityRow>,
    val facts: List<FactRow>, val evidence: List<ProofRow>
)
internal data class EntityRow(val id: String, val type: String, val name: String,
                             val confidence: String, val reason: String)
internal data class FactRow(val idx: Int, val subject: String, val predicate: String,
                           val target: String?, val literal: String?, val dating: String,
                           val confidence: String, val reason: String)
internal data class ProofRow(val owner: String, val seq: Int, val fragment: Int,
                            val quote: String, val start: Int, val end: Int)
