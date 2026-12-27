package nl.vdzon.hkh.zoekproeftuin.article

import nl.vdzon.hkh.zoekproeftuin.article.model.Update

/** Zoek met één openbare vraag. De ontvanger krijgt het voorlopige antwoord, bronnen en
 * vervolgens onafhankelijke updates voor verificatie en artikel. Een fout beëindigt alleen
 * de betreffende taak. Een afgebroken controle geeft nooit de status gecontroleerd. */
interface ArchiveAnswer {
    fun answer(question: String, literal: Boolean, send: (Update) -> Unit)
}
