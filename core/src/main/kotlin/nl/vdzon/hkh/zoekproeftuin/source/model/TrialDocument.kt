package nl.vdzon.hkh.zoekproeftuin.source.model

/**
 * Eén onveranderlijke documentversie. [fields] bevat de oorspronkelijke waarden van alle
 * beschikbare openbare tekstvelden. Bewijsposities verwijzen naar precies deze tekenreeksen.
 * [title] is een weergavenaam. Bij bidprentjes combineren we hiervoor voor- en achternaam.
 */
data class TrialDocument(
    val id: Long,
    val collection: String,
    val number: String,
    val title: String?,
    val fields: Map<String, String>
)
