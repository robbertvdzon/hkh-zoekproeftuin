package nl.vdzon.hkh.zoekproeftuin.extraction

import nl.vdzon.hkh.zoekproeftuin.extraction.model.*
import nl.vdzon.hkh.zoekproeftuin.extraction.model.Finding

interface Claims {
    /** Letterlijke tekst in bron-ID, bewering of bewijs. Lege filters zijn vrij.
     * Nieuwste eerst vanaf offset 0, zonder score. Rij 21 geeft een volgende pagina aan. */
    fun search(query: ClaimQuery): List<Finding>
}
