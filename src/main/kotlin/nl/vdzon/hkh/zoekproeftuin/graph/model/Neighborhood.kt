package nl.vdzon.hkh.zoekproeftuin.graph.model

import nl.vdzon.hkh.zoekproeftuin.archive.model.Edge
import nl.vdzon.hkh.zoekproeftuin.archive.model.Node

data class Neighborhood(val focus: String, val nodes: List<Node>, val edges: List<Edge>)
