package nl.vdzon.hkh.zoekproeftuin

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.*
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.impl.JdbcCallRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.impl.JdbcInspection
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.impl.JdbcReviewRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.impl.JdbcRunRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.impl.JdbcTypeRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.FieldHit
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Reservation
import nl.vdzon.hkh.zoekproeftuin.source.internal.PublicSourcesService
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.impl.PostgresSourceRepository
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.module.kotlin.jacksonObjectMapper

@EnabledIfEnvironmentVariable(named="HKH_TEST_DB",matches="hkh_modules_test")
class OntologyDatabaseTest {
    private val source = DriverManagerDataSource("jdbc:postgresql://127.0.0.1:54330/hkh_modules_test","proeftuin","local-only")
    private val db = JdbcTemplate(source)
    private val sources = PublicSourcesService(PostgresSourceRepository(db))
    private val tx = TransactionTemplate(DataSourceTransactionManager(source))
    private val json = jacksonObjectMapper()
    private val types = Classification(JdbcTypeRepository(db), json)
    private val messages = mutableListOf<String>()
    private val client = object : ModelClient {
        override fun ready(batchReview: Boolean) = true
        override fun send(model: Model, body: String): String {
            if (model == Model.FABLE) return json.writeValueAsString(mapOf(
                "stop_reason" to "end_turn", "usage" to mapOf("input_tokens" to 100,"output_tokens" to 50),
                "content" to listOf(mapOf("type" to "text","text" to messages.removeFirst()))
            ))
            val choice = mapOf("finish_reason" to "stop","message" to mapOf("content" to messages.removeFirst()))
            return json.writeValueAsString(mapOf("choices" to listOf(choice),
                "usage" to mapOf("prompt_tokens" to 100,"completion_tokens" to 50)))
        }
    }
    private val worker = Workflow(
        JdbcRunRepository(db), JdbcCallRepository(db), sources, types,
        Review(JdbcReviewRepository(db), json, types), client, json, tx
    )

    @Test
    fun `twee bronnen met dezelfde term tellen apart en Fable controleert eenmaal aan het einde`() {
        Flyway.configure().dataSource(source).load().migrate()
        tx.executeWithoutResult { status ->
            status.setRollbackOnly()
            preparePair()
            val hit = """{"kind":"E","id":null,"name":"Duiventil","term":"duiventil","quote":"duiventil","definition":"Verblijf voor duiven"}"""
            messages.add("""{"results":[{"position":2,"hits":[$hit]},{"position":1,"hits":[$hit]}]}""")
            worker.tick()
            val type = types.types().single { it.name=="Duiventil" }
            assertEquals(2L, type.sources)
            assertEquals(2, worker.progress().processed)
            messages.add("""{"decisions":[{"id":${type.id},"action":"ACCEPT","reason":"Herkenbaar gebouw"}]}""")
            worker.tick()
            worker.tick()
            assertEquals("DONE", worker.progress().state)
            assertEquals("ACTIVE", types.types().single { it.id==type.id }.status)
            val calls = JdbcInspection(db,json,sources).calls()
            assertEquals(listOf(Model.FABLE.code,Model.TERRA.code), calls.map { it.path("model").asString() })
        }
    }

    @Test
    fun `dubbel bronnummer blokkeert de groep zonder deelresultaat of automatische herkansing`() {
        Flyway.configure().dataSource(source).load().migrate()
        tx.executeWithoutResult { status ->
            status.setRollbackOnly()
            preparePair()
            messages.add("""{"results":[{"position":1,"hits":[]},{"position":1,"hits":[]}]}""")
            worker.tick()
            worker.tick()
            assertEquals("ERROR",worker.progress().state)
            assertEquals(0,worker.progress().processed)
            assertEquals(350L,worker.progress().spent)
        }
    }

    private fun preparePair() {
        insertSource(1, "rode duiventil")
        insertSource(2, "witte duiventil")
        db.update("delete from ontology.ontology_queue")
        val planner = QueuePreparation(JdbcRunRepository(db), sources, json)
        assertTrue(planner.prepare(2, 2, 5000000, listOf("test/1","test/2"), false,
            collectionRules = true, flatList = true, batchReview = true))
        assertTrue(worker.setRunning(true))
    }

    @Test
    fun `platte lijst koppelt veldnamen en zoektermen aan hetzelfde type en telt unieke bronnen`() {
        Flyway.configure().dataSource(source).load().migrate()
        tx.executeWithoutResult { status ->
            status.setRollbackOnly()
            insertSource(1, "voorhamer")
            db.update("delete from ontology.ontology_queue")
            val runs = JdbcRunRepository(db)
            val planner = QueuePreparation(runs, sources, json)
            assertTrue(planner.prepare(1, 1, 2000000, listOf("test/1"), false, false, flatList = true))
            val initial = types.types()
            assertTrue(runs.current().flatList)
            val baseline = JdbcInspection(db, json, sources).growth().single()
            assertEquals(119, baseline.path("types").asInt())
            assertEquals(83, baseline.path("aliases").asInt())
            assertEquals(mapOf("E" to 55,"G" to 31,"R" to 33), initial.groupingBy { it.kind }.eachCount())
            assertTrue(initial.all { it.parent == null && it.sources == 0L })
            val fields = listOf(
                FieldHit("straat", "Testweg", "E", "Straat"),
                FieldHit("jaar", "1910", "G", "Publicatie"),
                FieldHit("vorm", "krantenartikel", "E", "Krantenartikel")
            )
            types.storeFields("test/1", fields)
            messages.add("""{"hits":[{"kind":"E","id":null,"name":"Voorhamer","definition":"Hamer",
                "term":"voorhamer","quote":"voorhamer"}]}""")
            assertTrue(worker.setRunning(true))
            worker.tick()
            worker.tick()
            assertEquals("DONE", worker.progress().state)
            val found = types.types().filter { it.sources > 0 }
            assertEquals(setOf("Weg", "Verschijning", "Artikel", "Hamer"), found.map { it.name }.toSet())
            assertTrue(found.all { it.sources == 1L })
        }
    }

    @Test
    fun `collectieproef bewaart rollen lokaal en stuurt uitsluitend de vrije tekst met de juiste prompt`() {
        Flyway.configure().dataSource(source).load().migrate()
        tx.executeWithoutResult { status ->
            status.setRollbackOnly()
            val header = MutableList(35) { "" }
            val row = MutableList(35) { "" }
            header[7] = "7:Auteur(s)"
            header[24] = "24:Uitgever"
            row[5] = "De molen"
            row[6] = "Verbouwing"
            row[7] = "Voorbeeld, Noor"
            row[19] = "Interne aantekening"
            row[21] = "1234"
            row[24] = "Uitgeverij Test"
            db.update("insert into source.source_record values ('test/1','artikelen','1',2,?,?,'test',true,'')",
                header.joinToString("\t"), row.joinToString("\t"))

            val runs = JdbcRunRepository(db)
            val planner = QueuePreparation(runs, sources, json)
            assertTrue(planner.prepare(1, 1, 2000000, listOf("test/1"), separateFields = false, collectionRules = true))
            assertTrue(runs.current().collectionRules)
            assertTrue(runs.current().separateFields)
            messages.add("""{"hits":[]}""")
            assertTrue(worker.setRunning(true))
            worker.tick()
            worker.tick()
            assertEquals("DONE", worker.progress().state)

            val request = db.queryForObject("select request::text from ontology.ontology_call", String::class.java)!!
            val sent = json.readTree(request).path("messages")
            assertTrue(sent.path(0).path("content").asString().contains("Artikel. Herken het onderwerp"))
            val input = json.readTree(sent.path(1).path("content").asString())
            assertEquals("De molen\nVerbouwing", input.path("text").asString())
            for (privateValue in listOf("Voorbeeld, Noor", "Interne aantekening", "Uitgeverij Test")) {
                assertFalse(request.contains(privateValue))
            }
            val found = types.types().filter { it.sources > 0 }.map { it.name }.toSet()
            assertEquals(setOf("Persoon", "Organisatie", "Geschreven door", "Uitgegeven door"), found)
        }
    }

    @Test
    fun `bidprentje krijgt veldbewijs zonder modelaanvraag en de volgende bron behoudt haar positie`() {
        Flyway.configure().dataSource(source).load().migrate()
        tx.executeWithoutResult { status ->
            status.setRollbackOnly()
            insertSource(1)
            insertSource(2)
            val columns = MutableList(26) { "" }
            columns[21] = "1234"
            columns[22] = "15-03-1900"
            val header = MutableList(26) { "" }
            header[22] = "22:Overleden op"
            db.update("update source.source_record set collection='bidprent',header=?,raw_line=? where id='test/1'",
                header.joinToString("\t"), columns.joinToString("\t"))
            db.update("update ontology.ontology_run set state='RUNNING',budget=2000000,separate_fields=true")
            worker.tick()
            assertEquals(1, worker.progress().processed)
            val view = JdbcInspection(db, json, sources)
            assertTrue(view.calls().isEmpty())
            val death = types.types().single { it.name == "Overlijden" }
            assertEquals(1L, death.sources)
            val proof = view.evidence(death.id).single()
            assertEquals("22:Overleden op", proof.path("field").asString())
            assertTrue(proof.path("call_id").isNull)

            messages.add("""{"hits":[]}""")
            worker.tick()
            worker.tick()
            assertEquals(2, view.calls().single().path("position").asInt())
            assertEquals("DONE", worker.progress().state)
        }
    }

    @Test
    fun `een onbevestigde aanvraag blokkeert een tweede betaling en stopt na tien minuten`() {
        Flyway.configure().dataSource(source).load().migrate()
        tx.executeWithoutResult { status ->
            status.setRollbackOnly()
            insertSource(1)
            db.update("update ontology.ontology_run set state='RUNNING',budget=2000000")
            val request = Reservation(1, Model.TERRA, "{}")
            JdbcCallRepository(db).reserve(java.util.UUID.randomUUID().toString(), request)

            worker.tick()
            assertEquals("RUNNING", worker.progress().state)
            db.update("update ontology.ontology_call set created_at=now()-interval '11 minutes'")
            worker.tick()
            assertEquals("ERROR", worker.progress().state)
            assertEquals("Onbevestigde aanvraag", worker.progress().issue)
            assertEquals(request.amount, worker.progress().reserved)
            assertEquals(1, JdbcInspection(db, json, sources).calls().size)
        }
    }

    @Test
    fun `één bron per stap en alleen bij wijzigingen een controle`() {
        Flyway.configure().dataSource(source).load().migrate()
        tx.executeWithoutResult { status ->
            status.setRollbackOnly()
            assertFalse(worker.setRunning(true))
            assertEquals(mapOf("E" to 51,"G" to 26,"R" to 28),types.types().groupingBy { it.kind }.eachCount())
            val initial = types.types().filter { it.kind=="E" }
            val roots = initial.filter { it.parent==null }.map { it.id }.toSet()
            assertEquals(8,roots.size)
            assertTrue(initial.all { it.parent==null || it.parent in roots })
            assertEquals(setOf("Plaats","Dorp","Stad"),initial.filter { it.id in 11L..13L && it.parent==10L }.map { it.name }.toSet())
            val water = types.types().single { it.id==16L }
            assertEquals("Water",water.name)
            assertTrue(types.types().none { it.parent==water.id })
            for (n in 1..3) insertSource(n)
            db.update("update ontology.ontology_run set state='PAUSED',every_n=2,budget=1")
            assertTrue(worker.setRunning(true))
            worker.tick()
            assertEquals("PAUSED",worker.progress().state)
            db.update("update ontology.ontology_run set budget=2000000")
            messages.add("""{"hits":[{"kind":"E","id":23,"term":"woning","quote":"woning"},{"kind":"E","id":null,"name":"Huis","definition":"Woning","parent":20,"term":"huis","quote":"huis"},{"kind":"E","id":22,"term":"burcht","alias":"burcht","quote":"burcht"}]}""")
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
            assertTrue(JdbcInspection(db,json,sources).invalid().isEmpty())
            assertEquals(2,JdbcInspection(db,json,sources).decisions().size)
        }
    }

    @Test
    fun `ontbrekende lijst bewaart verbruik maar rolt alle treffers terug`() {
        Flyway.configure().dataSource(source).load().migrate()
        try {
            tx.executeWithoutResult {
                insertSource(1)
                db.update("update ontology.ontology_run set state='RUNNING',budget=2000000")
            }
            messages.add("""{"geenHits":[]}""")
            worker.tick()
            assertEquals("ERROR",worker.progress().state)
            assertEquals(0,worker.progress().processed)
            assertEquals(350L,worker.progress().spent)
            assertEquals(0L,types.types().sumOf { it.sources })
            assertFalse(worker.setRunning(true))
        } finally {
            db.update("delete from ontology.ontology_call where position=1 and status='FAILED'")
            db.update("delete from ontology.ontology_queue where source_id='test/1'")
            db.update("delete from source.source_record where id='test/1'")
            db.update("update ontology.ontology_run set state='DRAFT',issue=null,budget=0")
        }
    }

    @Test
    fun `twee zoekvarianten van een nieuw type tellen als één bron en behouden hun bewijs`() {
        Flyway.configure().dataSource(source).load().migrate()
        tx.executeWithoutResult { status ->
            status.setRollbackOnly()
            insertSource(1, "Een voorhamer en een houten hamer.")
            db.update("update ontology.ontology_run set state='PAUSED',budget=2000000")
            messages.add("""{"hits":[
                {"kind":"E","id":null,"name":"Hamer","parent":45,"definition":"Slaggereedschap",
                 "term":"voorhamer","alias":"voorhamer","quote":"Een voorhamer"},
                {"kind":"E","id":null,"name":"Hamer","parent":45,"definition":"Slaggereedschap",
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
            val hits = JdbcInspection(db,json,sources).evidence(accepted.id)
            assertEquals("test",hits.first().path("title").asString())
            assertEquals(accepted.aliases.toSet(),hits.map { it.path("term").asString() }.toSet())
        }
    }

    @Test
    fun `één antwoord voor drie categorieën met twee ongeldige treffers`() {
        Flyway.configure().dataSource(source).load().migrate()
        tx.executeWithoutResult { status ->
            status.setRollbackOnly()
            insertSource(1,"De publicatie vermeldt de publicatie van een boek. Anna is kind van Bert.")
            val initial = types.types()
            val document = initial.single { it.kind=="E" && it.name=="Publicatie" }.id
            val event = initial.single { it.kind=="G" && it.name=="Publicatie" }.id
            val relation = initial.single { it.kind=="R" && it.name=="Ouder van" }.id
            messages.add("""{"hits":[
                {"kind":"E","id":$document,"term":"publicatie","quote":"De publicatie"},
                {"kind":"G","id":$event,"term":"publicatie","quote":"publicatie van een boek"},
                {"kind":"R","id":$relation,"term":"kind van","quote":"Anna is kind van Bert."},
                {"kind":"R","id":$event,"term":"boek","quote":"boek"},
                {"kind":"E","id":1,"term":"Piet","quote":"Piet"}
            ]}""")
            db.update("update ontology.ontology_run set state='PAUSED',budget=2000000")
            assertTrue(worker.setRunning(true))
            worker.tick()
            assertEquals(1,worker.progress().processed)
            assertEquals(100L,worker.progress().tokensIn)
            assertEquals(3L,types.types().sumOf { it.sources })
            assertEquals(2,db.queryForObject("select count(*) from ontology.ontology_invalid",Int::class.java))
            assertTrue(JdbcInspection(db,json,sources).evidence(relation).single().path("reversed").asBoolean())
        }
    }

    @Test
    fun `Astra kan een gebeurtenis niet met een entiteit samenvoegen`() {
        Flyway.configure().dataSource(source).load().migrate()
        tx.executeWithoutResult { status ->
            status.setRollbackOnly()
            insertSource(1,"De reis.")
            messages.add("""{"hits":[{"kind":"G","id":null,"term":"reis","quote":"De reis.",
                "name":"Reis","definition":"Verplaatsing naar elders."}]}""")
            db.update("update ontology.ontology_run set state='PAUSED',budget=2000000")
            assertTrue(worker.setRunning(true))
            worker.tick()
            val id = types.types().single { it.name=="Reis" }.id
            messages.add("""{"decisions":[{"id":$id,"action":"MERGE","target":1,"reason":"test"}]}""")
            worker.tick()
            val change = JdbcInspection(db,json,sources).decisions().single()
            assertEquals("REVIEW",change.path("action").asString())
            assertEquals("REVIEW",change.path("after_value").path("status").asString())
        }
    }

    private fun insertSource(n: Int, text: String = "woning huis burcht") {
        val row = MutableList(26) { "" }
        row[6]=text
        row[21]="1234"
        db.update("insert into source.source_record values (?,'artikelen',?,?,'',?,'test',true,'')",
            "test/$n",n.toString(),n+1,row.joinToString("\t"))
        db.update("insert into ontology.ontology_queue values (?, ?, false)", n,"test/$n")
    }
}
