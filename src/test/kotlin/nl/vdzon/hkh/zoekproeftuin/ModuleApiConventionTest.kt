package nl.vdzon.hkh.zoekproeftuin

import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.web.bind.annotation.RestController

class ModuleApiConventionTest {
    private val root = ZoekproeftuinApplication::class.java.packageName
    private val classes = ClassFileImporter().withImportOption(ImportOption.DoNotIncludeTests())
        .importPackages(root).filter { it.packageName != root && it.simpleName != "package-info" }

    @Test
    fun `alleen interfaces en expliciete domeintypen zijn publiek binnen de modulith`() {
        val domainTypes = setOf("inspection.DatabaseTable", "source.SourceRecord", "extraction.Claim", "ontology.OntologyProgress", "source.PublicSource")
        for (type in classes) {
            val path = type.packageName.removePrefix("$root.").split('.')
            if (path.size == 1) {
                assertTrue(type.isInterface || type.name.removePrefix("$root.") in domainTypes, type.name)
            } else {
                assertTrue(path[1] in setOf("api", "internal"), type.name)
            }
        }
    }

    @Test
    fun `restcontrollers staan in api`() {
        classes.filter { it.isAnnotatedWith(RestController::class.java) }.forEach {
            assertTrue(it.packageName.endsWith(".api"), it.name)
        }
    }
}
