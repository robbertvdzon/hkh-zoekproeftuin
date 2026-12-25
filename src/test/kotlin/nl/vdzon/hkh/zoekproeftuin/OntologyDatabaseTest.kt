package nl.vdzon.hkh.zoekproeftuin

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.*
import nl.vdzon.hkh.zoekproeftuin.source.internal.PublicSourceReader
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.module.kotlin.jacksonObjectMapper

@EnabledIfEnvironmentVariable(named="HKH_TEST_DB",matches="ontology_test_07")
class OntologyDatabaseTest {
    private val source = DriverManagerDataSource("jdbc:postgresql://127.0.0.1:54330/ontology_test_07","proeftuin","local-only")
    private val db = JdbcTemplate(source)
    private val tx = TransactionTemplate(DataSourceTransactionManager(source))
    private val json = jacksonObjectMapper()
    private val types = Classification(db,json)
    private val messages = mutableListOf<String>()
    private val client = object : ModelClient {
        override fun ready() = true
        override fun send(body: String): String {
            val choice = mapOf("finish_reason" to "stop","message" to mapOf("content" to messages.removeFirst()))
            return json.writeValueAsString(mapOf("choices" to listOf(choice),
                "usage" to mapOf("prompt_tokens" to 100,"completion_tokens" to 50)))
        }
    }
    private val worker = Workflow(db,tx,json,PublicSourceReader(db),types,Review(db,json,types),client)

    @Test
    fun `één bron per stap en alleen bij wijzigingen een controle`() {
        Flyway.configure().dataSource(source).load().migrate()
        tx.executeWithoutResult { status ->
            status.setRollbackOnly()
            assertFalse(worker.setRunning(true))
            assertEquals(51,types.types().size)
            val initial = types.types()
            val roots = initial.filter { it.parent==null }.map { it.id }.toSet()
            assertEquals(8,roots.size)
            assertTrue(initial.all { it.parent==null || it.parent in roots })
            assertEquals(setOf("Plaats","Dorp","Stad"),initial.filter { it.id in 11L..13L && it.parent==10L }.map { it.name }.toSet())
            val water = types.types().single { it.id==16L }
            assertEquals("Water",water.name)
            assertTrue(types.types().none { it.parent==water.id })
            for (n in 1..3) insertSource(n)
            db.update("update ontology_run set state='PAUSED',every_n=2,budget=1")
            assertTrue(worker.setRunning(true))
            worker.tick()
            assertEquals("PAUSED",worker.progress().state)
            db.update("update ontology_run set budget=2000000")
            messages.add("""{"hits":[{"id":23,"term":"woning","quote":"woning"},{"id":null,"name":"Huis","definition":"Woning","parent":20,"term":"huis","quote":"huis"},{"id":22,"term":"burcht","alias":"burcht","quote":"burcht"}]}""")
            messages.add("""{"hits":[]}""")
            assertTrue(worker.setRunning(true))
            worker.tick()
            assertTrue(worker.setRunning(false))
            worker.tick()
            assertEquals(1,worker.progress().processed)
            val id = types.types().single { it.name=="Huis" }.id
            assertTrue(worker.setRunning(true))
            worker.tick()
            messages.add("""{"decisions":[{"id":$id,"action":"MERGE","target":23,"reason":"gelijk"},{"id":22,"action":"ALIAS","name":"burcht","reason":"test"}]}""")
            worker.tick()
            assertEquals(1L,types.types().single { it.id==23L }.sources)
            assertTrue("burcht" in types.types().single { it.id==22L }.aliases)
            messages.add("""{"hits":[]}""")
            worker.tick()
            worker.tick()
            assertEquals("DONE",worker.progress().state)
            assertEquals(400L,worker.progress().tokensIn)
            assertEquals(2,Inspection(db,json).decisions().size)
        }
    }

    @Test
    fun `ongeldig citaat bewaart verbruik maar rolt alle treffers terug`() {
        Flyway.configure().dataSource(source).load().migrate()
        try {
            tx.executeWithoutResult {
                insertSource(1)
                db.update("update ontology_run set state='RUNNING',budget=2000000")
            }
            messages.add("""{"hits":[{"id":23,"term":"woning","quote":"woning"},{"id":1,"term":"onbekend","quote":"onbekend"}]}""")
            worker.tick()
            assertEquals("ERROR",worker.progress().state)
            assertEquals(0,worker.progress().processed)
            assertEquals(350L,worker.progress().spent)
            assertEquals(0L,types.types().sumOf { it.sources })
            assertFalse(worker.setRunning(true))
        } finally {
            db.update("delete from ontology_call where position=1 and status='FAILED'")
            db.update("delete from ontology_queue where source_id='test/1'")
            db.update("delete from source_record where id='test/1'")
            db.update("update ontology_run set state='DRAFT',issue=null,budget=0")
        }
    }

    @Test
    fun `twee zoekvarianten van een nieuw type tellen als één bron en behouden hun bewijs`() {
        Flyway.configure().dataSource(source).load().migrate()
        tx.executeWithoutResult { status ->
            status.setRollbackOnly()
            insertSource(1, "Een voorhamer en een houten hamer.")
            db.update("update ontology_run set state='PAUSED',budget=2000000")
            messages.add("""{"hits":[
                {"id":null,"name":"Hamer","parent":45,"definition":"Slaggereedschap",
                 "term":"voorhamer","alias":"voorhamer","quote":"Een voorhamer"},
                {"id":null,"name":"Hamer","parent":45,"definition":"Slaggereedschap",
                 "term":"houten hamer","alias":"houten hamer","quote":"een houten hamer"}
            ]}""")
            assertTrue(worker.setRunning(true))
            worker.tick()
            val hammer = types.types().single { it.name=="Hamer" }
            assertTrue(hammer.aliases.isEmpty())
            messages.add("""{"decisions":[
                {"id":${hammer.id},"action":"ALIAS","name":"voorhamer","reason":"zoekvariant"},
                {"id":${hammer.id},"action":"ACCEPT","reason":"herbruikbaar type"},
                {"id":${hammer.id},"action":"ALIAS","name":"houten hamer","reason":"materiaalvariant"}
            ]}""")
            worker.tick()
            val accepted = requireNotNull(types.types().owner("voorhamer"))
            assertEquals(hammer.id,accepted.id)
            assertEquals(1L,accepted.sources)
            assertEquals(setOf("voorhamer","houten hamer"),accepted.aliases.toSet())
            val hits = Inspection(db,json).evidence(accepted.id)
            assertEquals(accepted.aliases.toSet(),hits.map { it.path("term").asString() }.toSet())
        }
    }

    private fun insertSource(n: Int, text: String = "woning huis burcht") {
        val row = MutableList(26) { "" }
        row[6]=text
        row[21]="1234"
        db.update("insert into source_record values (?,'artikelen',?,?,'',?,'test',true,'')",
            "test/$n",n.toString(),n+1,row.joinToString("\t"))
        db.update("insert into ontology_queue values (?, ?, false)", n,"test/$n")
    }
}
