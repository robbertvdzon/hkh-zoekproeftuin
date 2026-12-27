package nl.vdzon.hkh.zoekproeftuin.article

import nl.vdzon.hkh.zoekproeftuin.article.model.*

/** Start een bewaarde aanvraag of volg dezelfde sleutel opnieuw vanaf het begin.
 * Geeft false als beide plaatsen bezet zijn. Dezelfde sleutel met andere invoer is ongeldig.
 * Een onderbroken verbinding stopt de verwerking niet. De reeks loopt van start tot done.
 * Vervolg, chat en wijziging gebruiken de sleutel van de eerdere lezing. */
interface ArchiveAnswer {
    fun follow(request: Request, send: (Update) -> Unit): Boolean
}
