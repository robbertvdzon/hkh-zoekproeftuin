package nl.vdzon.hkh.zoekproeftuin.archive.model

/** De interne sleutel is ook bij ontbrekende titels en herhaalde nummers uniek. */
data class DocumentEntry(
    val id: String, val collection: String, val number: String, val title: String, val facts: Int
)

/** Een zoekhint. Gelijke namen zijn geen vastgestelde identiteit tussen twee documenten. */
data class RelatedDocument(val source: DocumentEntry, val matches: List<String>)
