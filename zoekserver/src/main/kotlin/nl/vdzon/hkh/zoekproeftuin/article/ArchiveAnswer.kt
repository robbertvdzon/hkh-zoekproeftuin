package nl.vdzon.hkh.zoekproeftuin.article

import nl.vdzon.hkh.zoekproeftuin.article.model.Update

/** Een concrete vraag levert een kort antwoord met broncontrole en eventueel een vervolgsleutel.
 * Open vragen leveren direct een artikel. Een vervolg gebruikt dezelfde vraag en bronnummers,
 * zonder nieuwe zoekactie. Een verlopen of ongeldige sleutel geeft alleen het bericht expired.
 * De kosten gelden per aanroep. */
interface ArchiveAnswer {
    fun answer(question: String, literal: Boolean, continuation: String?, send: (Update) -> Unit)
}
