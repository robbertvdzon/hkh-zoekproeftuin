package nl.vdzon.hkh.zoekproeftuin.openai

import nl.vdzon.hkh.zoekproeftuin.openai.model.OpenAiAnswer

/** Eén betaalde aanroep via OpenAi. Fouten stoppen de aanroep zonder herhaling of routewissel. */
interface OpenAi {
    /** Vraag een JSON-object. De uitvoerlimiet is in tokens. Weiger afgebroken antwoorden. */
    fun complete(model: String, instructions: String, text: String, limit: Int): OpenAiAnswer

    /** Beschikbaarheid van een lokale sleutel. Dit verifieert geen saldo. */
    fun configured(): Boolean

    /** Verzend exact het vooraf gebudgetteerde JSON-bericht van de typeproef en bewaar het ruwe antwoord. */
    fun submit(body: String): String

    /** Eén vector voor één tekst in oorspronkelijke dimensie. Geen opslag of herhaling. */
    fun embed(model: String, text: String): List<Double>
}
