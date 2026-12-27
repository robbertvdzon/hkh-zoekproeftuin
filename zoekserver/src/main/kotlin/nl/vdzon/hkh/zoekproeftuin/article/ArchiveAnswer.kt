package nl.vdzon.hkh.zoekproeftuin.article

import nl.vdzon.hkh.zoekproeftuin.article.model.Update

/** Een concrete vraag levert een kort antwoord met broncontrole en eventueel een vervolgsleutel.
 * Open vragen leveren direct een artikel. Een vervolg gebruikt dezelfde vraag en bronnummers,
 * zonder nieuwe zoekactie. Een verlopen of ongeldige sleutel geeft alleen het bericht expired.
 * Een wijziging vereist de sleutel van een nagekeken artikel en geeft een afzonderlijk voorstel.
 * Een redactiezoekactie behoudt de oorspronkelijke nummers en voegt uitsluitend nieuwe bronnen achteraan toe.
 * Na een onderbroken controle geeft resume een tijdelijke sleutel. Geef die als continuation
 * zonder adjustment mee om alleen de ontbrekende alinea’s met dezelfde bronversies te controleren.
 * De kosten gelden per aanroep. */
interface ArchiveAnswer {
    fun answer(question: String, literal: Boolean, continuation: String?, adjustment: String?, send: (Update) -> Unit)
}
