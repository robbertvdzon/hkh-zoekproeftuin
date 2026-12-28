package nl.vdzon.hkh.zoekproeftuin.extraction.internal.database

import nl.vdzon.hkh.zoekproeftuin.extraction.QualityControl

/** Alleen de eigenaar van het extractieschema leest of corrigeert de onderliggende rijen. */
internal interface QualityRepository : QualityControl
