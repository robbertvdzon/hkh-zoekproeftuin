package nl.vdzon.hkh.zoekproeftuin

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.PreviewTypes
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.Proposal
import nl.vdzon.hkh.zoekproeftuin.extraction.model.Claim
import nl.vdzon.hkh.zoekproeftuin.graph.internal.GraphTypes
import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.TypeCatalog
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.impl.PostgresTypeRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.model.*
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.mockito.Mockito
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource

class TypeCatalogTest {
    private val hammer = ArchiveType("E195", TypeKind.E, "Hamer", listOf("voorhamer"),
        null, null, emptyList(), 15, 10)

    @Test
    fun `graph herkent eenduidige termen zonder de pijl om te draaien`() {
        val first = hammer.copy(id = "R001", kind = TypeKind.R, name = "Ouder van",
            aliases = listOf("verwant"), inverse = listOf("kind van"))
        val second = first.copy(id = "R002", name = "Grootouder van")
        val labels = GraphTypes(listOf(first, second))
        assertEquals(mapOf("ouder van" to "R001"), labels.identify(listOf("ouder van", "verwant", "kind van")))
        assertEquals(mapOf("Voorhamer" to "E195"), GraphTypes(listOf(hammer)).identify(listOf("Voorhamer")))
    }

    @Test
    fun `extractie accepteert alleen bekende codes van de juiste soort`() {
        val ontology = Mockito.mock(Ontology::class.java)
        Mockito.`when`(ontology.entityTypes()).thenReturn(listOf(hammer))
        val rules = PreviewTypes(ontology)
        assertTrue(rules.instructions().contains("E195 Hamer | voorhamer"))
        val claim = Claim("A", "is", "B", null, "certain", "A is B", 0, 0, "QUOTED", "")
        val proposal = Proposal("A", "is", "B", null, "certain", "A is B", subjectType = hammer.id)
        assertEquals(hammer.id, rules.classify(claim, proposal).subjectType)
        assertThrows(IllegalArgumentException::class.java) {
            rules.classify(claim, proposal.copy(predicateType = hammer.id))
        }
        assertThrows(IllegalArgumentException::class.java) {
            rules.classify(claim, proposal.copy(objectType = "E999"))
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "HKH_ARCHIVE_TEST", matches = "true")
    fun `PostgreSQL levert de drie archieflijsten en bewaart de oude typen apart`() {
        val source = DriverManagerDataSource("jdbc:postgresql://127.0.0.1:54330/hkh_modules_test","proeftuin","local-only")
        Flyway.configure().dataSource(source).load().migrate()
        val db = JdbcTemplate(source)
        val catalog = TypeCatalog(PostgresTypeRepository(db))
        assertEquals(580, catalog.entityTypes().size)
        assertEquals(255, catalog.eventTypes().size)
        assertEquals(40, catalog.relationTypes().size)
        assertEquals(115, catalog.entityTypes().sumOf { it.aliases.size })
        assertEquals("E195", catalog.search(TypeQuery("VOORHAMER")).single().id)
        assertEquals("Ouder van", catalog.search(TypeQuery("kind van", TypeKind.R)).single().name)
        assertTrue(catalog.search(TypeQuery("voorhamer", TypeKind.G)).isEmpty())
        assertTrue(catalog.search(TypeQuery("%")).isEmpty())
        assertEquals(catalog.eventTypes().drop(4).take(2), catalog.search(TypeQuery("", TypeKind.G, 4, 2)))
        assertTrue(db.queryForObject("select to_regclass('ontology_history.ontology_run') is not null", Boolean::class.java)!!)
    }
}
