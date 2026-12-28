package nl.vdzon.hkh.zoekproeftuin.extraction

import nl.vdzon.hkh.zoekproeftuin.extraction.model.*

/** Handmatige correcties gelden steeds voor één record in de gekozen lezing. */
interface QualityControl {
    /** Append-only. False als de gekozen lezing of bewering niet meer bij dit document hoort. */
    fun assess(review: Assessment): Boolean

    /** Aantallen lokale records en aparte bronnen per type in de gekozen lezingen. */
    fun usage(documents: List<Long>): List<TypeUsage>

    /** Twintig lokale entiteiten of beweringen van dit type, vanaf offset nul. */
    fun examples(documents: List<Long>, type: String, offset: Int): List<TypeExample>

    /** Ook beweringen zonder lijn. Geef de geselecteerde entiteit voorrang boven naamgenoten. */
    fun linkedClaims(documents: List<Long>, type: String, name: String, selected: Long): List<EntityClaim>

    fun counts(documents: List<Long>): QualityCounts

    /** entity = zonder type, pending = te beoordelen, claim = alle feiten. Nieuwste eerst, 20 per pagina. */
    fun list(documents: List<Long>, kind: String, offset: Int): List<CheckItem>

    /** Alleen als het document nog in de selectie zit en de lezing actueel is. */
    fun claim(documents: List<Long>, id: Long): CheckItem?

    /** Ken een bestaand E-type toe aan één onbekende entiteit. False bij een gelijktijdige wijziging. */
    fun classify(documents: List<Long>, id: Long, change: Correction): Boolean

    /** Bewaar de vorige tekst en markeer de nieuwe tekst voor beoordeling. Het bewijs blijft intact. */
    fun correct(documents: List<Long>, id: Long, change: Correction): Boolean
}
