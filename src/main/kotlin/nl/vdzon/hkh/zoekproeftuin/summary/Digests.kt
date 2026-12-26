package nl.vdzon.hkh.zoekproeftuin.summary

import nl.vdzon.hkh.zoekproeftuin.summary.model.*

interface Digests {
    /** Selecteer de samenvatting uit dezelfde lezing. Tokenverbruik staat bij de feitextractie. */
    fun find(documentId: Long): Digest?
    fun save(input: DigestInput)
    /** Zoek letterlijk in beide teksten, maximaal 100 actuele versies, op aflopend documentnummer. */
    fun search(query: String): List<Digest>
}
