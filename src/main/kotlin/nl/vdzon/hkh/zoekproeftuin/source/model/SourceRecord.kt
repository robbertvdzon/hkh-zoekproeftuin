package nl.vdzon.hkh.zoekproeftuin.source.model

/**
 * Eén beschreven catalogusrecord. [text] volgt de leesversie uit module 3.
 * [fields] bevat uitsluitend de geselecteerde, onbewerkte velden met hun
 * nulgebaseerde TSV-index. Alleen daarin zoeken we letterlijk bewijs.
 */
data class SourceRecord(val id: String, val title: String, val text: String, val fields: Map<Int, String>)
