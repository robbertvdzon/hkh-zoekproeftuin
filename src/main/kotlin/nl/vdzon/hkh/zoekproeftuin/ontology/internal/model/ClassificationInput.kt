package nl.vdzon.hkh.zoekproeftuin.ontology.internal.model

internal data class ClassificationInput<T>(val text: String, val types: List<T>)
