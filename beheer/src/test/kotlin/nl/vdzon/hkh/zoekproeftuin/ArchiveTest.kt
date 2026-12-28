package nl.vdzon.hkh.zoekproeftuin

import java.nio.file.Path
import java.sql.DriverManager
import nl.vdzon.hkh.zoekproeftuin.archive.FactArchive
import nl.vdzon.hkh.zoekproeftuin.archive.internal.*
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.ImportRepository
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.SnapshotRepository
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.impl.PostgresArchiveRepository
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.impl.PostgresDocumentRepository
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.impl.PostgresImportRepository
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.impl.SqliteSnapshotRepository
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.model.*
import nl.vdzon.hkh.zoekproeftuin.archive.model.*
import nl.vdzon.hkh.zoekproeftuin.graph.internal.SourceGraph
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.junit.jupiter.api.io.TempDir
import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import org.mockito.Mockito
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.transaction.support.TransactionTemplate

class ArchiveTest {
    @Test
    fun `richting en afstand blijven behouden bij cycli en parallelle feiten`() {
        val archive = Mockito.mock(FactArchive::class.java)
        val nodes = listOf("A", "B", "C").map { Node("doc", "1", it, it, "Plaats", "e0") }
        fun edge(i: Int, from: String, to: String) = Edge(i, from, to, "Naast", "", "hoog")
        val edges = listOf(edge(0,"A","B"), edge(1,"B","C"), edge(2,"C","A"), edge(3,"A","B"))
        Mockito.`when`(archive.vertices("doc")).thenReturn(nodes)
        Mockito.`when`(archive.edges("doc")).thenReturn(edges)
        val graph = SourceGraph(archive, Mockito.mock(Ontology::class.java))
        fun indices(depth: Int, direction: String) =
            graph.explore("doc", "A", depth, direction)!!.edges.map { it.idx }

        assertEquals(listOf(0,3), indices(1,"out"))
        assertEquals(listOf(2), indices(1,"in"))
        assertEquals(listOf(0,3,1), indices(2,"out"))
        assertEquals(listOf(0,2,3,1), indices(3,"both"))
        assertNull(graph.explore("doc", "X", 1, "both"))
    }

    @Test
    fun `controle telt Unicode codepunten en weigert ontbrekend of afwijkend bewijs`() {
        val importer = ArchiveImporter(Mockito.mock(SnapshotRepository::class.java),
            Mockito.mock(ImportRepository::class.java), TransactionTemplate())
        val doc = Document("doc","test","1","1","model","test","","","🌳 Noor","{}")
        val proof = ProofRow("e0", 0, 1, "Noor", 2, 6)
        val entity = EntityRow("N","Persoon","Noor","hoog","")
        val source = Snapshot(doc, Revision("1","1",""), listOf(entity), emptyList(), listOf(proof))
        importer.validate(source)
        assertThrows(IllegalArgumentException::class.java) { importer.validate(source.copy(evidence = emptyList())) }
        val wrong = proof.copy(quote = "Joop")
        assertThrows(IllegalArgumentException::class.java) { importer.validate(source.copy(evidence = listOf(wrong))) }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "HKH_ARCHIVE_TEST", matches = "true")
    fun `authentieke opslagroute behoudt naamgenoten en vervangt alleen gewijzigde bronnen`(@TempDir dir: Path) {
        val file = dir.resolve("test.sqlite")
        createSources(file)
        val data = DriverManagerDataSource("jdbc:postgresql://127.0.0.1:54330/hkh_modules_test","proeftuin","local-only")
        org.flywaydb.core.Flyway.configure().dataSource(data).load().migrate()
        val tx = TransactionTemplate(DataSourceTransactionManager(data))
        val db = JdbcTemplate(data)
        tx.executeWithoutResult { status ->
            status.setRollbackOnly()
            val importer = ArchiveImporter(SqliteSnapshotRepository(file.toString()), PostgresImportRepository(db), tx)
            val archive = LocalArchive(PostgresArchiveRepository(db), importer)
            assertEquals(2, archive.sync().changed)
            assertEquals(0, archive.sync().changed)
            assertEquals(Inventory(2,2,2,4),archive.inventory())
            val search = Search("noor","","","",0,10)
            val index = LocalDocumentIndex(PostgresDocumentRepository(db))
            assertEquals(listOf("a", "b"), index.documents(search).map { it.id })
            assertEquals("bakker", index.facts("a").single().value)
            val suggestion = index.related("a", 0, 10).single()
            assertEquals("b", suggestion.source.id)
            assertEquals(listOf("Persoon · Noor"), suggestion.matches)
            assertTrue(index.related("a", 1, 10).isEmpty())
            assertEquals(2, archive.nodes(search).size)
            assertEquals(2, archive.search(search.copy(text="bakker")).size)
            assertEquals(1, SourceGraph(archive, Mockito.mock(Ontology::class.java)).explore("a","e/N",1,"both")!!.edges.size)
            DriverManager.getConnection("jdbc:sqlite:$file").use {
                it.createStatement().execute("update runs set stamp='2' where key='b'")
            }
            assertEquals(1, archive.sync().changed)
            assertEquals("Noor",archive.evidence("b","e0").single().quote)
            assertEquals(Inventory(2,2,2,4),archive.inventory())
        }
    }

    private fun createSources(file: Path) {
        DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
            connection.createStatement().use { sql ->
                sql.execute("create table sources(key,collection,number,version,header,source,metadata)")
                sql.execute("create table runs(key,model,selection,status,notes,stamp)")
                sql.execute("create table entities(key,localId,type,name,confidence,reason)")
                sql.execute("create table facts(key,idx,subject,predicate,object,value,whenText,confidence,reason)")
                sql.execute("create table evidence(key,owner,seq,fragment,quote,locations)")
                for (id in listOf("a","b")) {
                    sql.execute("insert into sources values('$id','test','$id','1','','Noor is bakker','{}')")
                    sql.execute("insert into runs values('$id','test','','candidate','','1')")
                    sql.execute("insert into entities values('$id','N','Persoon','Noor','hoog','')")
                    sql.execute("insert into facts values('$id',0,'N','Beroep',null,'bakker','','hoog','')")
                    sql.execute("insert into evidence values('$id','e0',0,1,'Noor','[[0,4]]')")
                    sql.execute("insert into evidence values('$id','f0',0,1,'Noor is bakker','[[0,14]]')")
                }
            }
        }
    }
}
