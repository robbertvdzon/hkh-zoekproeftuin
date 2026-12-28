package nl.vdzon.hkh.zoekproeftuin

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.modulith.ApplicationModule
import org.springframework.modulith.core.ApplicationModules

class ModulithArchitectureTest {
    private val application = ZoekproeftuinApplication::class.java
    private val modules = ApplicationModules.of(application)

    @Test
    fun `modules respecteren hun publieke grenzen`() {
        modules.verify()
    }

    @Test
    fun `alle modules hebben expliciet goedgekeurde afhankelijkheden`() {
        val dependencies = mapOf(
            "ingestion" to setOf("source", "source::model", "extraction"),
            "management" to setOf("summary", "summary::model", "vector", "vector::model", "search", "search::model", "extraction", "extraction::model", "source", "source::model", "ontology", "ontology::model", "codex", "codex::model", "graph", "graph::model"),
            "workbench" to setOf("source", "source::model", "graph", "graph::model", "search", "search::model", "codex", "codex::model", "inspection"),
            "vector" to setOf("openrouter", "openrouter::model", "source", "source::model", "inspection", "inspection::model"),
            "search" to setOf("summary", "vector", "vector::model", "graph", "graph::model", "source", "source::model", "extraction", "extraction::model"),
            "archive" to setOf(),
            "codex" to setOf(),
            "extraction" to setOf("ontology", "ontology::model", "source", "source::model", "openai", "openai::model", "openrouter", "openrouter::model", "codex", "codex::model", "inspection", "inspection::model", "summary", "summary::model"),
            "graph" to setOf("source", "source::model", "ontology", "ontology::model", "archive", "archive::model", "inspection", "inspection::model", "extraction", "extraction::model"),
            "inspection" to setOf(),
            "ontology" to setOf("inspection", "inspection::model"),
            "openai" to setOf(),
            "openrouter" to setOf(),
            "source" to setOf("inspection", "inspection::model"),
            "summary" to setOf("inspection", "inspection::model", "source", "source::model")
        )
        assertEquals(dependencies.keys, modules.map { it.identifier.toString() }.toSet())
        dependencies.forEach { (name, expected) ->
            val metadata = Class.forName("${application.packageName}.$name.package-info")
            val module = requireNotNull(metadata.getAnnotation(ApplicationModule::class.java))
            assertEquals(expected, module.allowedDependencies.toSet())
        }
    }
}
