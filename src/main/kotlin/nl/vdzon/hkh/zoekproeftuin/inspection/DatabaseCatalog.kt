package nl.vdzon.hkh.zoekproeftuin.inspection

import nl.vdzon.hkh.zoekproeftuin.inspection.model.DatabaseTable

/** Lees de structuur van de lokale proeftuin zonder de inhoud van tabellen op te halen. */
interface DatabaseCatalog {
    /**
     * Geeft per zichtbare gewone tabel één regel, gesorteerd op schema en tabelnaam.
     * Inclusief Flyway, exclusief systeemtabellen en views. Zonder tabellen is de lijst leeg.
     * Een onbereikbare database geeft een DataAccessException, nooit een lege lijst.
     */
    fun listTables(): List<DatabaseTable>
}
