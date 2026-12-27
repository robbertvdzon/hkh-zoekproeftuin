package nl.vdzon.hkh.zoekproeftuin.vector

import nl.vdzon.hkh.zoekproeftuin.vector.model.*

/** Semantische index van de vrijgegeven velden. Alleen een expliciete import voegt documenten toe. */
interface VectorIndex {
    /** Vul ontbrekende documentversies aan. Bij uitval blijven afgeronde documenten bruikbaar. */
    fun build(): IndexState
    /** Aantallen actuele documenten en daarvan volledig geïndexeerde documenten. */
    fun status(): IndexState
    /** Beste passage per actuele bron op aflopende cosinusgelijkenis, maximaal 50. Leeg bij een lege index. */
    fun search(query: String): List<VectorHit>
}
