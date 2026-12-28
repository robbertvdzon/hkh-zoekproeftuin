package nl.vdzon.hkh.zoekproeftuin.summary.model

data class Digest(val documentId: Long, val summary: String, val compressedText: String)
data class DigestInput(val digest: Digest, val model: String, val prompt: String, val method: String, val extractionRunId: Long)
