package nl.vdzon.hkh.zoekproeftuin.graph.internal

import nl.vdzon.hkh.zoekproeftuin.graph.internal.database.model.LocalIdentity
import nl.vdzon.hkh.zoekproeftuin.source.model.LocationFields

/** Tweede aanwijzing naast exact dezelfde naam en type. Een fotoadres bewijst
 * niets over een afgebeelde kerk, een fotograaf of een andere persoon. */
internal object LocationMatch {
    private val placeName = Regex("""[\p{L}][\p{L} ’'.-]{2,80}""")
    private val unknown = setOf("onbekend", "onbekende plaats", "diverse", "n.v.t.", "omgeving", "geen")

    fun key(entity: LocalIdentity, fields: LocationFields?): String? {
        if (fields == null) return null
        val name = entity.name.trim().lowercase()
        if (name.length < 4 || name in unknown) return null
        val place = when (entity.typeId) {
            "E553", "E368" -> if (fields.street.clean() == name) fields.place else null
            "E558" -> if (fields.district.clean() == name) fields.place else null
            "E040" -> {
                if (fields.restingPlace.clean() != name || name.count { it == ',' } != 1) return null
                if (name.substringBefore(',').trim().split(' ').distinct().size < 3) return null
                name.substringAfter(',')
            }
            else -> null
        }
        return place.clean()?.takeIf { it !in unknown && placeName.matches(it) }
    }

    private fun String?.clean() = this?.trim()?.lowercase()
}
