package nl.vdzon.hkh.zoekproeftuin.source

import nl.vdzon.hkh.zoekproeftuin.source.model.SourceRecord

import java.nio.file.Path

/** De zeven HKH-exports, met stabiele sleutels van de vorm collectie/nummer. */
interface Archive {
    /**
     * Bewaart alle rijen en levert de beschreven records in bestandsvolgorde.
     * Dezelfde import is veilig te herhalen. Een afwijkend bestand, dubbel nummer
     * of gewijzigde bron breekt de transactie af zodat bestaand bewijs geldig blijft.
     */
    fun importDirectory(directory: Path): List<SourceRecord>

    /** Eerste twaalf beschreven artikelen met 180–1300 tekens in veld 6, in exportvolgorde.
     * Zonder import is het resultaat leeg. Leest uitsluitend de lokale momentopname.
     */
    fun articleSample(): List<SourceRecord>
}
