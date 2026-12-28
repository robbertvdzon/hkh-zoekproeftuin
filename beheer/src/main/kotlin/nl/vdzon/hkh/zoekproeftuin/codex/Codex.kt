package nl.vdzon.hkh.zoekproeftuin.codex

import nl.vdzon.hkh.zoekproeftuin.codex.model.CodexAnswer

interface Codex {
    /** Eén tijdelijke CLI-sessie via ChatGPT. Null betekent pauze bij ontbrekende
     * login, limiet, timeout of onvolledig antwoord. Nooit overschakelen op de API. */
    fun complete(model: String, instructions: String, text: String): CodexAnswer?
}
