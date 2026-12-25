package nl.vdzon.hkh.zoekproeftuin.extraction

import nl.vdzon.hkh.zoekproeftuin.extraction.model.Claim

import nl.vdzon.hkh.zoekproeftuin.source.model.SourceRecord

/** Leest rechtstreeks uit bronvelden, zonder netwerk, opslag of koppeling van naamgenoten. */
interface ClaimExtractor {
    /**
     * Levert voor een bidprent eerst geboorte en dan overlijden, voor zover ingevuld.
     * De waarde is een ISO-datum of, bij twijfel, de originele tekst met status REVIEW.
     * Lege velden en andere collecties leveren geen datumclaim op.
     */
    fun extractDates(record: SourceRecord): List<Claim>
}
