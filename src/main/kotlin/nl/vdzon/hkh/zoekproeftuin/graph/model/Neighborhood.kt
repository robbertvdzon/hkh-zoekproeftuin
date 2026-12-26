package nl.vdzon.hkh.zoekproeftuin.graph.model

import nl.vdzon.hkh.zoekproeftuin.archive.model.Edge
import nl.vdzon.hkh.zoekproeftuin.archive.model.Node

/** Per origineel label de eenduidige typesleutel, indien bekend. */
data class Neighborhood(
    val focus: String,
    val nodes: List<Node>,
    val edges: List<Edge>,
    val entityTypes: Map<String, String>,
    val predicateTypes: Map<String, String>
)
