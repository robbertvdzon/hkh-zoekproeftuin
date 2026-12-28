package nl.vdzon.hkh.zoekproeftuin.extraction.internal.database

import nl.vdzon.hkh.zoekproeftuin.extraction.model.Claim

/** Bewaar analyse en beweringen als één transactie. */
internal interface ClaimStore {
    /** Is de bron al met deze methode en versie verwerkt? */
    fun exists(source: String, method: String, version: String): Boolean

    /** Bewaar antwoord en beweringen eenmaal. Een ander antwoord vraagt een nieuwe versie. */
    fun save(source: String, method: String, version: String, response: String, claims: List<Claim>)
}
