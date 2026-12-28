package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.database.ExtractionRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service

@Service
@Profile("trial")
internal class ReadingPrompts(ontology: Ontology, private val db: ExtractionRepository) {
    companion object { const val VERSION = "archive-1" }

    private val types by lazy { ontology.entityTypes() + ontology.relationTypes() + ontology.eventTypes() }
    val codes by lazy { types.associate { it.id to it.id } }
    private val rules by lazy {
        listOf("instructions", "summary", "claims", "evidence", "types").joinToString("\n") { resource(it) }
    }
    private val catalog by lazy {
        types.joinToString("\n") { type ->
            listOfNotNull(type.id, type.name, type.direction, type.definition?.takeIf { type.id.startsWith("R") })
                .joinToString(" ")
        }
    }

    private fun resource(name: String) =
        requireNotNull(javaClass.getResource("/prompts/extraction/$name.txt")).readText().trim()

    fun build(collection: String, extra: String = ""): String {
        require(collection.matches(Regex("[a-z]+")))
        return listOf(rules, resource("collections/$collection"), extra, catalog)
            .filter(String::isNotBlank).joinToString("\n")
    }

    fun bundle(collection: String, guided: Boolean) = build(collection, if (guided) resource("bundle") else "")

    fun forDocument(doc: TrialDocument, model: String, method: String): String {
        if (method == "OpenAI") return build(doc.collection, resource("single"))
        val previous = db.partial(doc.id, model, VERSION) ?: return build(doc.collection)
        val unknown = Regex("""\b[EGR]\d{3,5}\b""").findAll(previous).map { it.value }
            .filterNot { it in codes }.distinct().take(12).toList()
        return build(doc.collection, if (unknown.isEmpty()) "" else resource("retry").format(unknown.joinToString()))
    }
}
