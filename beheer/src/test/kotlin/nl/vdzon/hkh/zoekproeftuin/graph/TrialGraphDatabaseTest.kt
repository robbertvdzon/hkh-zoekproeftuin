package nl.vdzon.hkh.zoekproeftuin.graph

import nl.vdzon.hkh.zoekproeftuin.source.model.LocationFields
import nl.vdzon.hkh.zoekproeftuin.extraction.TrialFacts
import nl.vdzon.hkh.zoekproeftuin.extraction.model.*
import nl.vdzon.hkh.zoekproeftuin.graph.internal.TrialGraphService
import nl.vdzon.hkh.zoekproeftuin.graph.internal.database.impl.PostgresGraphRepository
import nl.vdzon.hkh.zoekproeftuin.graph.model.*
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.transaction.support.TransactionTemplate

/** Alleen op de lege, aparte hkh_trial_graph_test database. Alle toegevoegde gegevens rollen terug. */
@EnabledIfEnvironmentVariable(named = "HKH_TRIAL_GRAPH_TEST", matches = "true")
class TrialGraphDatabaseTest {
    private val data = DriverManagerDataSource(
        "jdbc:postgresql://127.0.0.1:54330/hkh_trial_graph_test", "proeftuin", "local-only"
    )
    private val db = JdbcTemplate(data)
    private val source = object : TrialFacts {
        var facts = (1L..3L).map { id ->
            GraphFact(id, id, "R025", "Lid van de vereniging", listOf(
                GraphParticipant(id, "E358", "Noor", "lid"),
                GraphParticipant(id + 10, "E511", if (id == 2L) "VV20" else "VV ’20", "vereniging")
            ))
        }

        override fun graphInput() = facts
        override fun search(query: String) = emptyList<ReadingHit>()
    }

    @Test
    fun `beoordelingen overleven een herbouw en verouderde bronnen verdwijnen uit de projectie`() {
        Flyway.configure().locations("classpath:trial").dataSource(data).load().migrate()
        TransactionTemplate(DataSourceTransactionManager(data)).executeWithoutResult { tx ->
            tx.setRollbackOnly()
            fixtures()
            val graph = TrialGraphService(source, PostgresGraphRepository(db)) { emptyMap() }
            assertEquals(GraphBuild(6, 3, 4), graph.rebuild())
            val group = graph.group(2)!!
            assertEquals(3, group.members.size)
            assertEquals(3, group.links.size)
            assertEquals(1, graph.explore(2)!!.links.size)
            assertNull(graph.group(999))
            val before = graph.explore(2)
            assertTrue(graph.preview(false).isNotEmpty())
            assertTrue(graph.preview(true).size <= graph.preview(false).size)
            assertEquals(before, graph.explore(2))
            assertEquals(3, graph.search(GraphQuery("VV20")).size)
            val same = graph.explore(2)!!.candidates.single()
            val other = graph.explore(3)!!.candidates.single()
            graph.decide(same.id, GraphDecision("bevestigd", "Zelfde geboortedatum en adres"))
            graph.decide(other.id, GraphDecision("afgewezen", "Tegenstrijdige geboortedata"))
            assertNull(graph.decide(same.id, GraphDecision("bevestigd", "Vervallen")))
            assertEquals(GraphBuild(5, 3, 2), graph.rebuild())
            assertEquals(2, graph.explore(1)!!.sources.size)
            assertTrue(graph.related(1).any { it.documentId == 2L && it.confirmed })
            assertEquals(2, graph.explore(1)!!.links.size)
            assertTrue(graph.explore(3)!!.candidates.isEmpty())
            source.facts = source.facts.take(2)
            assertEquals(GraphBuild(3, 2, 1), graph.rebuild())
            assertNull(graph.explore(3))
            source.facts = emptyList()
            assertEquals(GraphBuild(0, 0, 0), graph.rebuild())
        }
    }

    @Test
    fun `correcties bewaren herkomst en weigeren vervangen of gelijktijdig gewijzigde gegevens`() {
        Flyway.configure().locations("classpath:trial").dataSource(data).load().migrate()
        TransactionTemplate(DataSourceTransactionManager(data)).executeWithoutResult { tx ->
            tx.setRollbackOnly()
            fixtures()
            val quality = nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.impl.PostgresQuality(
                org.springframework.jdbc.core.simple.JdbcClient.create(db))
            val docs = listOf(1L)
            db.update("update extraction.entity set type_id=null where id=1")
            val review = Assessment(1, 1, 1, "claim", "handmatig", "goed", "Citaat nagekeken")
            assertTrue(quality.assess(review))
            assertTrue(quality.assess(review.copy(claimId=null, subject="summary")))
            assertFalse(quality.assess(review.copy(claimId=2)))
            assertFalse(quality.assess(review.copy(documentId=2)))
            val type = Correction("Noor", "E358", "Persoonsnaam in de bron")
            assertEquals(1L, quality.counts(docs).untyped)
            assertFalse(quality.classify(listOf(2L), 1, type))
            assertTrue(quality.classify(docs, 1, type))
            assertFalse(quality.classify(docs, 1, type))
            val text = Correction("Lid", "Mogelijk lid", "Datum onzeker")
            assertTrue(quality.correct(docs, 1, text))
            assertFalse(quality.correct(docs, 1, text))
            assertEquals("te beoordelen", quality.claim(docs, 1)?.status)
            assertEquals("Lid", db.queryForObject("select previous_value from extraction.adjustment where claim_id=1", String::class.java))
            db.update("update extraction.run set status='vervangen' where id=1")
            assertFalse(quality.correct(docs, 1, text.copy(previous="Mogelijk lid")))
            assertEquals(0L, quality.counts(docs).readings)
        }
    }

    @Test
    fun `zoek ook zonder lijn en houd gelijknamige kerken apart tot beoordeling`() {
        Flyway.configure().locations("classpath:trial").dataSource(data).load().migrate()
        TransactionTemplate(DataSourceTransactionManager(data)).executeWithoutResult { tx ->
            tx.setRollbackOnly()
            fixtures()
            val repo = PostgresGraphRepository(db)
            val graph = TrialGraphService(source, repo) { emptyMap() }
            val church = GraphParticipant(1, "E241", "R.K. Voorbeeld Kerk", "gebouw")
            val other = church.copy(entityId = 2, name = "Sint-Voorbeeldkerk")
            source.facts = listOf(
                GraphFact(1, 1, "R025", "Eén deelnemer", listOf(church)),
                GraphFact(2, 2, "R025", "Drie deelnemers", listOf(other) + source.facts[1].participants.mapIndexed { i, p ->
                    p.copy(entityId = if (i == 0) 3 else 12)
                })
            )
            assertEquals(GraphBuild(4, 0, 1), graph.rebuild())
            val rows = repo.evidence().filter { it.description != null }
            assertEquals(4, rows.size)
            assertEquals("voorbeeldkerk", rows.first().searchName)
            assertEquals(rows.toSet(), graph.preview(false).filter { it.description != null }.toSet())
            val match = graph.explore(2)!!.candidates.single()
            graph.decide(match.id, GraphDecision("afgewezen", "Verschillende plaatsen"))
            graph.rebuild()
            assertTrue(graph.explore(2)!!.candidates.isEmpty())
            source.facts = emptyList()
            graph.rebuild()
            assertTrue(repo.evidence().isEmpty())
        }
    }

    @Test
    fun `gelijke weg in dezelfde plaats is herhaalbaar en vervalt als de plaats wijzigt`() {
        Flyway.configure().locations("classpath:trial").dataSource(data).load().migrate()
        TransactionTemplate(DataSourceTransactionManager(data)).executeWithoutResult { tx ->
            tx.setRollbackOnly()
            fixtures()
            source.facts = source.facts.map { f ->
                f.copy(participants = listOf(f.participants.first().copy(typeId = "E553", name = "Lentelaan")))
            }
            val address = LocationFields("Zonstad","Lentelaan",null,null)
            val fields = mutableMapOf(1L to address, 2L to address, 3L to address.copy(place = "Maandorp"))
            val graph = TrialGraphService(source, PostgresGraphRepository(db)) { fields }
            repeat(2) { assertEquals(GraphBuild(2, 0, 1), graph.rebuild()) }
            assertEquals(2, graph.explore(1)!!.sources.size)
            val candidate = graph.explore(3)!!.candidates.single()
            fields[2L] = address.copy(place = null)
            graph.decide(candidate.id, GraphDecision("afgewezen", "Andere plaats"))
            fields[3L] = address
            assertEquals(3, graph.rebuild().nodes)
            assertEquals(1, graph.explore(1)!!.sources.size)
        }
    }

    @Test
    fun `nieuwe OCR verwijdert alleen oude feiten en bewaart de gedeelde identiteit`() {
        Flyway.configure().locations("classpath:trial").dataSource(data).load().migrate()
        TransactionTemplate(DataSourceTransactionManager(data)).executeWithoutResult { tx ->
            tx.setRollbackOnly()
            fixtures()
            val graph = TrialGraphService(source, PostgresGraphRepository(db)) { emptyMap() }
            graph.rebuild()
            val same = graph.explore(2)!!.candidates.single()
            graph.decide(same.id, GraphDecision("bevestigd", "Zelfde geboortedatum en adres"))
            graph.rebuild()
            db.update("""
                insert into source.document(id,record_id,version,origin,metadata_hash,raw_header,raw_line,ocr,ocr_hash)
                values(4,1,2,'test','test','test','test','Late tekst','nieuw')
            """)
            for (table in listOf("extraction.claim","extraction.entity","graph.match","graph.connection","graph.fact")) {
                assertEquals(0,db.queryForObject("select count(*) from $table where document_id=1",Int::class.java))
            }
            assertEquals(2, db.queryForObject("select count(*) from extraction.claim",Int::class.java))
            assertEquals(2, db.queryForObject("select count(*) from source.document where record_id=1",Int::class.java))
            assertEquals(1, db.queryForObject("select count(*) from graph.node where id=1",Int::class.java))
            assertEquals("vervangen", db.queryForObject("select status from extraction.run where id=1",String::class.java))
        }
    }

    private fun fixtures() {
        db.execute("""
            insert into source.record(id,collection,number) select i,'test',i::text from generate_series(1,3) i;
            insert into source.document(id,record_id,version,origin,metadata_hash,raw_header,raw_line)
                select id,id,1,'test','test','test','test' from source.record;
            insert into extraction.run(id,document_id,method,model,prompt_version,catalog_version,status,input_snapshot)
                overriding system value select id,id,'test','test','test','test','gekozen','{}' from source.record;
            insert into extraction.entity(id,document_id,run_id,type_id,name,confidence,proof_status,passages,source_key)
                overriding system value
                select id+delta,id,id,code,label,'hoog','volledig','[]',code from source.record
                cross join (values(0,'E358','Noor'),(10,'E511','VV ’20')) v(delta,code,label);
            insert into extraction.claim(id,document_id,run_id,type_id,description,modality,confidence,passages,
                                         kind,proof_status,source_key,status)
                overriding system value select id,id,id,'R025','Lid','gesteld','hoog','[]','relatie',
                                              'volledig','f1','aanvaard' from source.record
        """)
    }
}
