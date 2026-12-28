package nl.vdzon.hkh.zoekproeftuin.extraction.internal.database

import nl.vdzon.hkh.zoekproeftuin.extraction.model.ArticleReading

internal interface ReadingRepository {
    /** Eerdere lezing van exact deze versie, indien beschikbaar. */
    fun read(version: Long): ArticleReading?
    /** Eerste lezing met identieke openbare invoer, model en instructies. */
    fun original(input: String, model: String, prompt: String): ArticleReading?
    /** Voeg één gecontroleerde lezing toe. Vervang nooit een bestaand antwoord. */
    fun save(reading: ArticleReading, input: String, prompt: String): ArticleReading
    /** Zoek de 50 nieuwste versies met deze letterlijke tekst in de samenvatting. */
    fun search(text: String): List<ArticleReading>
}
