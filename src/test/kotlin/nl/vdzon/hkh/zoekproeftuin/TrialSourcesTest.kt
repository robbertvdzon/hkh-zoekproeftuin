package nl.vdzon.hkh.zoekproeftuin

import nl.vdzon.hkh.zoekproeftuin.source.internal.*
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.impl.PostgresTrialDocuments
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.model.LatestDocument
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.junit.jupiter.api.io.TempDir
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.transaction.support.TransactionTemplate
import java.nio.file.Path
import kotlin.io.path.*

class TrialSourcesTest {
    @TempDir lateinit var root: Path

    private val windows = charset("windows-1252")
    private val header = (0..34).joinToString("\t") { if (it == 2) "2:Artikelnummer" else "$it:veld" }
    private val master get() = root.resolve("artikelen/artikelen.txt")
    private val updates get() = root.resolve("artikelen/updates.txt")

    private fun row(number: String, title: String, stamp: String, publication: String = "2026") =
        MutableList(35) { "" }.apply {
            this[2] = number
            this[5] = title
            this[19] = "alleen intern"
            this[21] = publication
            this[34] = "$stamp|beheer"
        }.joinToString("\t")

    @Test
    fun `werkbank neemt de nieuwste rij en volledige OCR eenmaal over zonder de export te wijzigen`() {
        master.parent.createDirectory()
        master.writeText("$header\n" + row("001", "Oud", "261230-11:00"), windows)
        val current = row("001", "Café", "261231-12:00")
        updates.writeText(current, windows)
        val ocr = master.parent.resolve("ocr").createDirectory().resolve("001.txt")
        ocr.writeText("één\r\ntwee")
        val sample = root.resolve("proef").createDirectory()
        sample.resolve("artikelen").createDirectory().resolve("artikelen.txt").writeText("$header\n", windows)
        val manifest = sample.resolve("selectie.json")
        manifest.writeText("[]")
        val files = SelectionFiles(root.toString(), sample.toString(), PostgresTrialDocuments(JdbcTemplate()),
            tools.jackson.databind.ObjectMapper())
        assertTrue(files.add(ExportLayout.ARTIKELEN, "001"))
        assertFalse(files.add(ExportLayout.ARTIKELEN, "001"))
        assertEquals(current, updates.readText(windows))
        assertEquals(current, sample.resolve("artikelen/updates.txt").readText(windows).trimEnd())
        assertArrayEquals(ocr.readBytes(), sample.resolve("artikelen/ocr/001.txt").readBytes())
        assertEquals("""[["artikelen","001"]]""", manifest.readText())
    }

    @Test
    fun `updates winnen bij gelijke tijd en aanvullende sleutels houden voorloopnullen`() {
        master.parent.createDirectory()
        master.writeText("$header\n" + row("001", "Oud", "261230-11:00"), windows)
        updates.writeText(listOf(
            row("001", "Café", "261230-11:00"),
            row("002", "Toegevoegd", "261230-10:00"),
            row("001", "Achterhaald", "261229-12:00")
        ).joinToString("\n"), windows)
        val rows = ZcbsFiles(root.toString()).readSelection(ExportLayout.ARTIKELEN).toList()
        assertEquals(listOf("001", "002"), rows.map { it.number })
        assertEquals(listOf("Café", "Toegevoegd"), rows.map { it.fields[5] })
        assertTrue(rows.all { it.origin == "updates.txt" })
    }

    @Test
    fun `samengevoegde update houdt versie en late OCR maakt een nieuwe versie`() {
        master.parent.createDirectory()
        master.writeText("$header\n" + row("001","Oud","261230-11:00"), windows)
        val current = row("001","Nieuw","261231-12:00")
        updates.writeText(current, windows)
        val files = ZcbsFiles(root.toString())
        fun read() = requireNotNull(files.read(ExportLayout.ARTIKELEN,"001"))
        val source = read()
        val previous = LatestDocument(7, 1, source.fields[34], source.metadataSha256, null, false)
        updates.deleteExisting()
        assertTrue(previous.reuse(read())!!.skipped)
        master.writeText("$header\n\n$current", windows)
        assertFalse(previous.reuse(read())!!.changed)
        val path = master.parent.resolve("ocr").createDirectory().resolve("001.txt")
        path.writeText("Integrale tekst")
        assertNull(previous.reuse(read()))
        val withText = previous.copy(id=8, version=2, ocrHash=read().ocrSha256, hasOcr=true)
        assertFalse(withText.reuse(read())!!.changed)
        path.writeText("Integrale tekst met extra alinea")
        assertNull(withText.reuse(read()))
        path.writeText(" ")
        assertTrue(withText.reuse(read())!!.skipped)
        path.deleteExisting()
        assertTrue(withText.reuse(read())!!.skipped)
        updates.writeText(row("001","Ingetrokken","261231-12:01","0"),windows)
        assertNull(withText.reuse(read()))
    }

    @Test
    fun `beheerinformatie blijft lokaal en elke collectie gebruikt unieke veldnamen`() {
        for (layout in ExportLayout.entries) {
            val mapping = TrialColumns.mapping(layout)
            assertEquals(mapping.size, mapping.values.toSet().size)
            assertEquals("internal_notes", mapping[19])
        }
        val privateNames = setOf("internal_notes", "local_path", "donor", "acquired_from", "owner", "raw_line")
        assertTrue(privateNames.intersect(TrialColumns.publicNames.toSet()).isEmpty())
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "HKH_TRIAL_SOURCE_TEST", matches = "true")
    fun `bronversies blijven leesbaar en zoekresultaten volgen alleen de laatste openbare versie`() {
        val ds = DriverManagerDataSource("jdbc:postgresql://127.0.0.1:54330/hkh_trial_source_test", "proeftuin", "local-only")
        val db = JdbcTemplate(ds)
        val ddl = javaClass.getResource("/trial/V2__sources.sql")!!.readText()
        TransactionTemplate(DataSourceTransactionManager(ds)).executeWithoutResult { tx ->
            tx.setRollbackOnly()
            db.execute(ddl)
            db.execute(javaClass.getResource("/trial/V6__search_spelling.sql")!!.readText())
            db.execute(javaClass.getResource("/trial/V8__keep_years_separate.sql")!!.readText())
            assertEquals("vv20 in 1980", db.queryForObject("select public.hkh_spelling('VV 20 in 1980')", String::class.java))
            val documents = PostgresTrialDocuments(db)
            val importer = TrialImporter(documents, root.toString())
            master.parent.createDirectory()
            val original = row("001", "Café", "261230-11:00")
            master.writeText("$header\n$original", windows)
            fun load() = importer.importOne("artikelen", "001")!!
            val first = load()
            assertFalse(load().changed)
            assertEquals(original, db.queryForObject("SELECT raw_line FROM source.document", String::class.java))
            assertTrue(documents.search("intern", 0).isEmpty())
            val ocr = "Veld 🌳\n" + "Lange tekst. ".repeat(1000) + "slotwoord VV ’20 12-03-1961"
            master.parent.resolve("ocr").createDirectory().resolve("001.txt").writeText(ocr)
            val second = load()
            assertTrue(second.changed)
            assertNull(documents.findCurrent(first.documentId))
            assertEquals(second.documentId,documents.findCurrent(second.documentId)!!.id)
            assertEquals(ocr, documents.find(second.documentId)!!.fields["ocr"])
            assertNull(documents.find(first.documentId)!!.fields["ocr"])
            assertEquals(second.documentId, documents.search("SLOTWOORD", 0).single().id)
            for (term in listOf("VV20", "VV '20", "VV-20", "vv 20")) {
                assertEquals(second.documentId, documents.search(term, 0).single().id)
            }
            assertTrue(documents.search("12031961", 0).isEmpty())
            master.parent.resolve("ocr/001.txt").deleteExisting()
            assertTrue(load().skipped)
            assertEquals(second.documentId, documents.current("artikelen").single())
            updates.writeText(row("001", "Nieuw", "261231-12:00", "0"), windows)
            assertTrue(load().changed)
            assertNull(documents.find(first.documentId))
            assertNull(documents.find(second.documentId))
            updates.deleteExisting()
            assertTrue(load().skipped)
            assertTrue(documents.current("artikelen").isEmpty())
            assertTrue(documents.search("", 0).isEmpty())
        }
    }
}
