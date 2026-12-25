package nl.vdzon.hkh.zoekproeftuin.ontology.internal.model

internal data class ReviewInput<T>(val changes: List<Proposal>, val types: List<T>)
