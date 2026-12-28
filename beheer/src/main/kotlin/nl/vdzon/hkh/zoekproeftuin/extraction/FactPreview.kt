package nl.vdzon.hkh.zoekproeftuin.extraction

import nl.vdzon.hkh.zoekproeftuin.extraction.model.Preview
import nl.vdzon.hkh.zoekproeftuin.extraction.model.PreviewQuery

interface FactPreview {
    /** Lees één publieke catalogustekst en controleer maximaal drie voorgestelde feiten.
     * Zonder opslag. Null betekent dat Codex pauzeert. Een ongeschikte bron of
     * ongeldig modelantwoord geeft een fout. API-routes kosten tegoed. */
    fun analyze(query: PreviewQuery): Preview?
}
