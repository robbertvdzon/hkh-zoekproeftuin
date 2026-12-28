package nl.vdzon.hkh.zoekproeftuin.openrouter

import nl.vdzon.hkh.zoekproeftuin.openrouter.model.OpenRouterAnswer
import nl.vdzon.hkh.zoekproeftuin.openrouter.model.OpenRouterVectors

/** Eén betaalde aanroep via OpenRouter. Fouten stoppen de aanroep zonder herhaling of routewissel. */
interface OpenRouter {
    /** Vraag een JSON-object. De uitvoerlimiet is in tokens. Weiger afgebroken antwoorden. */
    fun complete(model: String, instructions: String, text: String, limit: Int): OpenRouterAnswer

    /** Vectoriseer een niet-lege lijst openbare teksten. Weiger ontbrekende of ongeldige vectoren. */
    fun embed(model: String, texts: List<String>): OpenRouterVectors
}
