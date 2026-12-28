package nl.vdzon.hkh.zoekproeftuin.search.internal.model

import nl.vdzon.hkh.zoekproeftuin.search.model.Hit

/** Eén treffer per document met de unieke zoekwoorden die erin voorkomen. */
internal data class DocumentMatch(val hit: Hit, val terms: Set<String>)
