package nl.vdzon.hkh.zoekproeftuin.source

import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument

/** Lees de gepubliceerde proefbronnen. Import en leesacties zijn gescheiden. */
interface TrialSources {
    /** Nieuwste vrijgegeven document-ID per bronsleutel in de collectie, op bronnummer als tekst. */
    fun current(collection: String): List<Long>

    /** Alle actuele, vrijgegeven IDs in vaste collectievolgorde en per collectie op bronnummer. */
    fun currentIds(): List<Long> = listOf(
        "archief", "artikelen", "beeldbank", "bidprent", "library", "objecten", "transcripties"
    ).flatMap(::current)

    /** Exact de gevraagde versie, inclusief de volledige OCR. Ontbrekend of afgeschermd geeft null. */
    fun find(id: Long): TrialDocument?

    /**
     * Zoek hoofdletterongevoelig naar een letterlijke deeltekst zoals 'Zeewind'.
     * Maximaal 100 actuele bronnen op collectie en bronnummer, zonder score.
     * Lege zoektekst kiest de eerste 100. Geen treffers geeft een lege lijst.
     */
    fun search(query: String): List<TrialDocument>
}
