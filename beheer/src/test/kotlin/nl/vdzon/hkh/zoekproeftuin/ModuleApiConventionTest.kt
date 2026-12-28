package nl.vdzon.hkh.zoekproeftuin

import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.stereotype.Repository
import org.springframework.web.bind.annotation.RestController

class ModuleApiConventionTest {
    private val root = ZoekproeftuinApplication::class.java.packageName
    private val classes = ClassFileImporter().withImportOption(ImportOption.DoNotIncludeTests())
        .importPackages(root).filter { it.packageName != root && it.simpleName != "package-info" }

    @Test
    fun `alleen interfaces en expliciete domeintypen zijn publiek binnen de modulith`() {
        val domainTypes = setOf(
            "vector.model.VectorHit", "vector.model.IndexState", "source.model.TextHit", "graph.model.SubjectIndex", "graph.model.GraphPaths", "graph.model.GraphEvidence", "search.model.SearchQuery", "search.model.SearchResult", "search.model.Ranking", "search.model.Hit", "search.model.Contribution", "search.model.DocumentInfo",
            "source.model.SourceImported", "source.model.LocationFields", "source.model.TrialDocument", "summary.model.Digest", "summary.model.DigestInput",
            "extraction.model.Assessment", "extraction.model.CheckItem", "extraction.model.QualityCounts", "extraction.model.Correction",
            "extraction.model.EntityClaim", "extraction.model.TypeUsage", "extraction.model.TypeExample",
            "extraction.model.GraphFact", "extraction.model.GraphParticipant", "extraction.model.ReadingHit",
            "graph.model.RelatedSource","graph.model.GraphQuery","graph.model.GraphNode","graph.model.GraphGroup", "graph.model.GraphView","graph.model.GraphBuild",
            "graph.model.GraphCandidate","graph.model.GraphDecision","graph.model.GraphLink","graph.model.GraphSource",
            "extraction.model.ArticleReading", "source.model.SourceVersion", "source.model.SourceQuery", "source.model.SourceContext", "source.model.SourceHit",
            "extraction.model.ClaimQuery", "extraction.model.Finding", "ontology.model.ArchiveType",
            "ontology.model.TypeQuery", "extraction.model.PreviewQuery", "extraction.model.Route",
            "extraction.model.Preview", "codex.model.CodexAnswer", "openai.model.OpenAiAnswer",
            "openrouter.model.OpenRouterAnswer",
            "openrouter.model.OpenRouterVectors",
            "archive.model.DocumentEntry", "archive.model.RelatedDocument",
            "archive.model.Inventory", "archive.model.SyncResult", "archive.model.Search",
            "archive.model.Fact", "archive.model.Passage", "archive.model.Document",
            "archive.model.Node", "archive.model.Edge", "graph.model.Neighborhood",
            "inspection.model.Snapshot", "inspection.model.SnapshotTable", "inspection.model.TablePage",
            "inspection.model.PageQuery", "inspection.model.DatabaseTable", "source.model.SourceRecord", "extraction.model.Claim", "ontology.model.TypeKind", "source.model.PublicSource")
        for (type in classes) {
            val path = type.packageName.removePrefix("$root.").split('.')
            if (path.size == 1 || path[1] == "model") {
                assertTrue(type.isInterface || type.name.removePrefix("$root.") in domainTypes, type.name)
            } else {
                assertTrue(path[1] in setOf("api", "internal"), type.name)
            }
        }
    }

    @Test
    fun `repositories hebben een eigen contract en dataklassen staan in model`() {
        classes.filter { it.isAnnotatedWith(Repository::class.java) }.forEach { type ->
            assertTrue(type.packageName.endsWith(".internal.database.impl"), type.name)
            val contracts = type.packageName.removeSuffix(".impl")
            assertTrue(type.rawInterfaces.any { it.packageName == contracts }, type.name)
        }
        classes.filter { type -> type.methods.any { it.name == "copy" } }.forEach { type ->
            assertTrue(type.packageName.endsWith(".model"), type.name)
        }
    }

    @Test
    fun `alle opslageigenaren hebben een publiek zoekcontract en houden JDBC intern`() {
        val owners = setOf("ingestion", "vector", "graph", "source", "archive", "ontology", "extraction", "inspection", "summary")
        for (owner in owners) {
            assertTrue(classes.any { type ->
                type.packageName == "$root.$owner" && type.isInterface &&
                    type.methods.any { it.name == "search" && it.rawParameterTypes.size == 1 }
            }, owner)
        }
        classes.filter { type ->
            type.directDependenciesFromSelf.any { it.targetClass.packageName.startsWith("org.springframework.jdbc") }
        }.forEach { assertTrue(it.packageName.endsWith(".internal.database.impl"), it.name) }
    }

    @Test
    fun `restcontrollers staan in api`() {
        classes.filter { it.isAnnotatedWith(RestController::class.java) }.forEach {
            assertTrue(it.packageName.endsWith(".api"), it.name)
        }
    }
}
