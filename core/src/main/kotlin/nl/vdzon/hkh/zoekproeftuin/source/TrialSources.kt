package nl.vdzon.hkh.zoekproeftuin.source

import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument

/** Lees de gepubliceerde proefbronnen. Import en leesacties zijn gescheiden. */
interface TrialSources {
    /** Nieuwste vrijgegeven document-ID per bronsleutel in de collectie, op bronnummer als tekst. */
    fun current(collection: String): List<Long>

    /** Alle actuele, vrijgegeven IDs in vaste collectievolgorde en per collectie op bronnummer. */
    fun currentIds(): List<Long>

    /** Alleen de jongste versie met dit document-ID en volledige OCR.
     * Geeft null bij vervallen, afgeschermde of onbekende ID's. Geschikt voor de leeswachtrij. */
    fun findCurrent(id: Long): TrialDocument?

    /** Lees de nog actuele openbare documenten in één keer. Onbekende IDs vallen weg. */
    fun currentById(ids: Collection<Long>): Map<Long,TrialDocument>

    /** Exact de gevraagde versie, inclusief volledige OCR. Geeft null bij een onbekende ID,
     * een afgeschermde versie of intrekking van de actuele publicatie. */
    fun find(id: Long): TrialDocument?

    /**
     * Zoek hoofdletterongevoelig naar een deeltekst. VV20 vindt ook VV ’20.
     * Vanaf offset maximaal 100 actuele bronnen op collectie en bronnummer, zonder score.
     * Lege zoektekst kiest de eerste 100. Geen treffers geeft een lege lijst.
     */
    fun search(query: String, offset: Int): List<TrialDocument>

    /** Zoek op exacte titel of op volledige naam in een bidprentje, zonder onderscheid
     * tussen hoofdletters en kleine letters. Bij partnernaam zoeken via de echtgenoot.
     * Maximaal twee actuele openbare documenten op ID. Twee betekent dubbelzinnig. */
    fun subjects(name: String, person: Boolean, viaPartner: Boolean): List<TrialDocument>
}
