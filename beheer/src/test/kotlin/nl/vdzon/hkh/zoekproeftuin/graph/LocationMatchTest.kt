package nl.vdzon.hkh.zoekproeftuin.graph

import nl.vdzon.hkh.zoekproeftuin.graph.internal.LocationMatch
import nl.vdzon.hkh.zoekproeftuin.graph.internal.database.model.LocalIdentity
import nl.vdzon.hkh.zoekproeftuin.source.model.LocationFields
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class LocationMatchTest {
    private val address = LocationFields("Zonstad", "Lentelaan", "Centrum", "Kerkhof van de Lente, Zonstad")
    private fun key(type: String, name: String, fields: LocationFields? = address) =
        LocationMatch.key(LocalIdentity(1,1,1,type,name),fields)

    @Test
    fun `plaats is alleen bruikbaar bij het juiste veld en type`() {
        assertEquals("zonstad", key("E553","Lentelaan"))
        assertEquals("zonstad", key("E558","Centrum"))
        assertEquals("zonstad", key("E040","Kerkhof van de Lente, Zonstad"))
        assertNull(key("E358","Lentelaan"))
        assertNull(key("E241","Lentelaan"))
        assertNull(key("E558","Lentelaan"))
        assertNull(key("E553","Lentelaan", null))
        assertNull(key("E553","Lentelaan", address.copy(place="onbekend")))
        assertNull(key("E040","Kerkhof, Zonstad", address.copy(restingPlace="Kerkhof, Zonstad")))
    }
}
