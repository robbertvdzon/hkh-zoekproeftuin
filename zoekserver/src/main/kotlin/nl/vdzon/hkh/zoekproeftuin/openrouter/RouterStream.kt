package nl.vdzon.hkh.zoekproeftuin.openrouter

/** Eén OpenRouter-verzoek. Geef iedere volledige regel uit het modelantwoord meteen door.
 * Alleen openbare invoer. Geen herkansing. Bij afbreken blijft eerder ontvangen tekst een concept. */
interface RouterStream {
    fun lines(instructions: String, input: String, maxTokens: Int, receive: (String) -> Unit)
}
