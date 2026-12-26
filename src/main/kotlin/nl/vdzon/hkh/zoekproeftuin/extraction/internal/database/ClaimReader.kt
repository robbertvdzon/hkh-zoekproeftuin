package nl.vdzon.hkh.zoekproeftuin.extraction.internal.database

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.model.ClaimRow

/** Zoek eerder opgeslagen beweringen en hun bewijs. */
internal interface ClaimReader {
    /** Zoek letterlijk, nieuwste eerst. Lege filters zijn vrij. Lees vanaf offset maximaal 21 rijen voor een pagina van 20. */
    fun find(text: String, state: String, method: String, offset: Int): List<ClaimRow>
}
