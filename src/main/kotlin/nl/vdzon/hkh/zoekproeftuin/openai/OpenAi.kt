package nl.vdzon.hkh.zoekproeftuin.openai

import nl.vdzon.hkh.zoekproeftuin.openai.model.OpenAiAnswer

/** Eén betaalde aanroep via OpenAi. Fouten stoppen de aanroep zonder herhaling of routewissel. */
interface OpenAi {
    /** Vraag een JSON-object. De uitvoerlimiet is in tokens. Weiger afgebroken antwoorden. */
    fun complete(model: String, instructions: String, text: String, limit: Int): OpenAiAnswer

    /** Eén vector voor één tekst in oorspronkelijke dimensie. Geen opslag of herhaling. */
    fun embed(model: String, text: String): List<Double>
}
