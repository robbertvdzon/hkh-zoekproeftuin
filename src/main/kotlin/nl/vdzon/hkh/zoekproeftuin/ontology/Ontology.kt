package nl.vdzon.hkh.zoekproeftuin.ontology

import nl.vdzon.hkh.zoekproeftuin.ontology.model.ArchiveType
import nl.vdzon.hkh.zoekproeftuin.ontology.model.TypeQuery

/** Gedeelde, alleen-lezen typenlijst. Alle lijsten staan op naam, dan op ID. */
interface Ontology {
    /** Alle concrete entiteittypen en zoektermen uit de controle van proef 15. */
    fun entityTypes(): List<ArchiveType>

    /** Alle gebeurtenissen uit de inventarisatie van proef 14. */
    fun eventTypes(): List<ArchiveType>

    /** Alle relaties uit proef 14, inclusief bekende omgekeerde formuleringen. */
    fun relationTypes(): List<ArchiveType>

    /** Zoek letterlijk in ID, hoofdterm, zoektermen en omgekeerde formuleringen.
     * Lege tekst vindt alles binnen de gekozen soort. Zonder soort doorzoek je alle drie.
     * Geen score. Vanaf offset 0, maximaal 100 resultaten. Geen treffer geeft een lege lijst.
     * Zo levert ‘voorhamer’ het type Hamer op. Een zoekterm kan meer dan één type vinden. */
    fun search(query: TypeQuery): List<ArchiveType>
}
