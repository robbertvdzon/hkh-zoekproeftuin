package nl.vdzon.hkh.zoekproeftuin.ingestion.internal.model

/** Eindresultaat van één poging. De repository begrenst automatische herkansingen. */
internal enum class JobOutcome { DONE, RETRY, SUPERSEDED }
