package nl.vdzon.hkh.zoekproeftuin.vector.model

data class VectorHit(val documentId: Long, val passage: String, val score: Double)
data class IndexState(val documents: Int, val indexed: Int, val model: String, val running: Boolean)
