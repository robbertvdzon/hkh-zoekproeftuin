package nl.vdzon.hkh.zoekproeftuin.inspection

import nl.vdzon.hkh.zoekproeftuin.inspection.model.PageQuery
import nl.vdzon.hkh.zoekproeftuin.inspection.model.TablePage

/** Een module kiest zelf welke eigen tabellen zij laat inspecteren. */
interface TableOwner {
    /** Volledig gekwalificeerde tabelnamen, bijvoorbeeld source.document. */
    val tables: Set<String>

    /** Lees één pagina via de eigenaar. De catalogus heeft eerst alle sleutelkolommen gevalideerd. */
    fun search(query: PageQuery): TablePage
}
