package nl.vdzon.hkh.zoekproeftuin.openrouter

/** Eén OpenRouter-verzoek. Geef iedere volledige regel uit het modelantwoord meteen door.
 * Retourneer de gerapporteerde kosten in dollars, of null bij onbekende kosten.
 * Alleen openbare invoer. Geen herkansing. Bij afbreken blijft eerder ontvangen tekst een concept. */
interface RouterStream {
    fun lines(instructions: String, input: String, maxTokens: Int, receive: (String) -> Unit): java.math.BigDecimal?
    /** De redacteur schrijft en controleert het artikel. Een apart model is instelbaar. */
    fun edit(instructions: String, input: String, maxTokens: Int, receive: (String) -> Unit) =
        lines(instructions,input,maxTokens,receive)

    /** Geef tekstdelen meteen door, ook midden in een woord. De ontvanger herkent zelf
     * volledige JSON-objecten. De standaardimplementatie ondersteunt regelgebaseerde lezers. */
    fun fragments(instructions: String, input: String, maxTokens: Int, editorial: Boolean,
                  receive: (String) -> Unit): java.math.BigDecimal? {
        val request = if (editorial) ::edit else ::lines
        return request(instructions, input, maxTokens) { receive(it + "\n") }
    }
}
