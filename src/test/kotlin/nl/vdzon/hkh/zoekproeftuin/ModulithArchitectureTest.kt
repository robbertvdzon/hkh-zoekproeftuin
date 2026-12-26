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
            "openai" to emptySet(), "codex" to emptySet(), "openrouter" to emptySet(),
            "archive" to emptySet(),
            "graph" to setOf("archive", "archive::model", "ontology", "ontology::model"),
            "inspection" to emptySet(), "source" to emptySet(),
            "extraction" to setOf("source", "source::model", "ontology", "ontology::model",
                "openai", "openai::model", "openrouter", "openrouter::model", "codex", "codex::model"),
            "ontology" to emptySet())
        assertEquals(dependencies.keys, modules.map { it.identifier.toString() }.toSet())
        dependencies.forEach { (name, expected) ->
            val metadata = Class.forName("${application.packageName}.$name.package-info")
            val module = requireNotNull(metadata.getAnnotation(ApplicationModule::class.java))
            assertEquals(expected, module.allowedDependencies.toSet())
        }
    }
}
