package nl.vdzon.hkh.zoekproeftuin.summary

import nl.vdzon.hkh.zoekproeftuin.summary.model.*

interface Digests {
    /** Selecteer de samenvatting uit dezelfde lezing. Tokenverbruik staat bij de feitextractie. */
    fun find(documentId: Long): Digest?
    fun save(input: DigestInput)
    /** Zoek in beide teksten (VV20 vindt ook VV ’20), maximaal 100 actuele versies, op aflopend documentnummer. */
    fun search(query: String): List<Digest>
}
