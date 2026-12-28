package nl.vdzon.hkh.zoekproeftuin.extraction

import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument

/** Eén documentversie per lezing. De aanroeper controleert de publicatiestatus. */
interface DocumentExtraction {
    /** Historische en actuele documenten met een gekozen lezing. */
    fun completed(): Set<Long>

    /** Bewaar poging, feiten en samenvatting. Null bij succes, anders een veilige foutmelding.
     * Controleer het stopsignaal ook tussen OCR-delen. Geen automatische betaalde uitwijkroute. */
    fun read(doc: TrialDocument, method: String, paused: () -> Boolean): String?
}
