package nl.vdzon.hkh.zoekproeftuin

import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.codex.model.CodexAnswer
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.*
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.impl.PostgresReadingRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.source.internal.*
import nl.vdzon.hkh.zoekproeftuin.source.internal.database.impl.PostgresVersionRepository
import nl.vdzon.hkh.zoekproeftuin.source.model.SourceQuery
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.junit.jupiter.api.io.TempDir
import org.mockito.Mockito
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.nio.file.Path
import kotlin.io.path.*

@EnabledIfEnvironmentVariable(named = "HKH_ARCHIVE_TEST", matches = "true")
class ZcbsTest {
    @TempDir lateinit var root: Path
    private val windows = charset("windows-1252")
    private val folder get() = root.resolve("artikelen")
    private val master get() = folder.resolve("artikelen.txt")
    private val updates get() = folder.resolve("updates.txt")
    private val header = (0..34).joinToString("\t") { if (it == 2) "2:Artikelnummer" else "$it:veld" }

    private fun row(title: String, date: String = "261201-10:00") = MutableList(35) { "" }.apply {
        this[2] = "00007"
        this[5] = title
        this[21] = "2026"
        this[34] = "$date|beheer"
    }.joinToString("\t")

    private fun checkImport(test: (VersionedSources, PostgresReadingRepository) -> Unit) {
        folder.createDirectory()
        master.writeText("$header\n${row("Oud")}", windows)
        val data = DriverManagerDataSource("jdbc:postgresql://127.0.0.1:54330/hkh_modules_test", "proeftuin", "local-only")
        org.flywaydb.core.Flyway.configure().dataSource(data).load().migrate()
        TransactionTemplate(DataSourceTransactionManager(data)).executeWithoutResult {
            it.setRollbackOnly()
            val db = JdbcTemplate(data)
            val sources = VersionedSources(ZcbsFiles(root.toString()), PostgresVersionRepository(db))
            test(sources, PostgresReadingRepository(db, jacksonObjectMapper()))
        }
    }

    @Test
    fun `updates en latere OCR blijven herleidbaar na samenvoeging`() = checkImport { sources, _ ->
        fun load() = sources.importOne("artikelen", "00007")!!
        val latest = row("Café")
        updates.writeText(listOf(row("Tussen"), latest, row("Eerder", "261101-11:00")).joinToString("\n"), windows)
        val first = load()
        assertEquals(2, first.line)
        assertEquals(latest, first.rawLine)
        assertNull(first.ocr)
        updates.deleteExisting()
        master.writeText("$header\n$latest", windows)
        assertEquals(first, load())
        val file = folder.resolve("ocr").createDirectory().resolve("00007.txt")
        file.writeText("één (1910–1920)", windows)
        val second = load()
        assertEquals("één (1910–1920)", second.ocr)
        assertEquals(4, LocalFacts(MemorialDates()).extract(second).single().startOffset)
        file.writeText("Anders 🏠")
        assertEquals("Anders 🏠", load().ocr)
        assertTrue(sources.search(SourceQuery("één")).isEmpty())
        assertEquals("Café", sources.search(SourceQuery("🏠")).single().title)
        file.deleteExisting()
        assertThrows(IllegalStateException::class.java) { load() }
        assertEquals(first, sources.read(first.id))
        assertEquals(second, sources.read(second.id))
        assertThrows(IllegalArgumentException::class.java) { sources.importOne("artikelen", "../7") }
        assertNull(sources.importOne("artikelen", "7"))
    }

    @Test
    fun `analyses gebruiken hele OCR en hergebruiken bij alleen beheerwijziging`() = checkImport { sources, repository ->
        val file = folder.resolve("ocr").createDirectory().resolve("00007.txt")
        file.writeText("tekst ".repeat(5000) + "Eindzin.")
        var calls = 0
        val fake = object : Codex {
            override fun complete(model: String, instructions: String, text: String): CodexAnswer {
                calls++
                assertTrue(text.contains("Eindzin."))
                assertFalse(text.contains("beheer"))
                return CodexAnswer("""{"summary":"Het dorpsplein.","facts":[]}""", 100, 8)
            }
        }
        val analysis = ArticleAnalysis(repository, fake, jacksonObjectMapper(), Mockito.mock(Ontology::class.java))
        fun analyze() = sources.importOne("artikelen", "00007")!!.let {
            analysis.analyze(it.id, sources.publicArticle(it)!!)!!
        }
        val first = analyze()
        assertEquals(first, analyze())
        updates.writeText(row("Oud", "261202-11:00"), windows)
        assertEquals(first.version, analyze().reusedFrom)
        assertEquals(1, calls)
        file.appendText(" Naschrift.")
        assertNull(analyze().reusedFrom)
        assertEquals(2, calls)
        assertEquals(3, analysis.search("PLEIN").size)
        file.appendText(" www.example.org")
        assertNull(sources.publicArticle(sources.importOne("artikelen", "00007")!!))
    }
}
