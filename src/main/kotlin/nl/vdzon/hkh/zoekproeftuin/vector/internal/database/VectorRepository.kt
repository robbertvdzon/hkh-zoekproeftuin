package nl.vdzon.hkh.zoekproeftuin.vector.internal.database

import nl.vdzon.hkh.zoekproeftuin.vector.model.VectorHit

internal interface VectorRepository {
    /** Elke schrijftransactie bevat alle fragmenten van één documentversie. */
    fun insert(document: Long, model: String, chunks: List<String>, vectors: List<List<Double>>)
    /** Documenten met een afgeronde indexering voor dit model. */
    fun indexed(model: String): Set<Long>
    /** Hoogste cosinus per toegestaan document, aflopend en bij gelijke score op document-ID. */
    fun nearest(model: String, documents: List<Long>, vector: List<Double>): List<VectorHit>
}
