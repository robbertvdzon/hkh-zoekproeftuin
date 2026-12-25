package nl.vdzon.hkh.zoekproeftuin.ontology.internal.model

/** Een type per onderbouwende kolom. Een datum zonder bekende betekenis blijft metadata. */
internal data class FieldHit(val field: String, val value: String, val kind: String, val name: String)
