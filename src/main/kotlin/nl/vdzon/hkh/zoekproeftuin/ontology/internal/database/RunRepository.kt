package nl.vdzon.hkh.zoekproeftuin.ontology.internal.database

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.QueuePlan
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Run

/** Beheert de voortgang van één proef. Posities beginnen bij 1. */
internal interface RunRepository {
    /** Lees de status zonder vergrendeling. */
    fun isRunning(): Boolean

    /** Houd de proef vast tot het einde van de transactie en geef de status terug. */
    fun lockState(): String

    /** Bewaar de wachtrij in volgorde en laat de proef gepauzeerd. */
    fun prepare(plan: QueuePlan)

    /** Start alleen een gepauzeerde, gefinancierde proef zonder lopende aanvraag. */
    fun resume(): Boolean

    /** Pauzeer een lopende proef. Geef false terug als de status niet veranderde. */
    fun pause(reason: String? = null): Boolean

    /** Blokkeer verdere verwerking en bewaar de foutmelding. */
    fun fail(reason: String)

    /** Sluit de proef na de laatste controle. */
    fun complete()

    /** Lees de bronsleutel op deze positie. Een ontbrekende of verwerkte positie is een fout. */
    fun pendingSourceId(position: Int): String

    /** Markeer één bron als verwerkt. Een tweede verwerking is een fout. */
    fun markProcessed(position: Int)

    /** Bewaar tot en met welke positie de voorstellen gecontroleerd zijn. */
    fun markReviewed(position: Int)

    /** Bewaar de aantallen typen en synoniemen na deze stap, ook na herbeoordeling. */
    fun recordGrowth(position: Int)

    /** Lees voortgang, controlemoment en budget in microdollars. */
    fun current(): Run
}
