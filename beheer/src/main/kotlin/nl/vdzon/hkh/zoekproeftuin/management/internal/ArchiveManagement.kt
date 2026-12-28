package nl.vdzon.hkh.zoekproeftuin.management.internal

import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.extraction.QualityControl
import nl.vdzon.hkh.zoekproeftuin.extraction.model.Correction
import nl.vdzon.hkh.zoekproeftuin.graph.TrialGraph
import nl.vdzon.hkh.zoekproeftuin.ontology.Ontology
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper

@Service
@Profile("trial")
internal class ArchiveManagement(
    private val sources: TrialSources, private val quality: QualityControl, private val graph: TrialGraph,
    private val types: Ontology, private val codex: Codex, private val json: ObjectMapper
) {
    /** Houd ook ongebruikte typen zichtbaar. De inventarisatie kan meer bronnen omvatten. */
    fun catalog(): Map<String, Any> = mapOf(
        "types" to types.entityTypes() + types.eventTypes() + types.relationTypes(),
        "usage" to quality.usage(sources.currentIds())
    )

    fun linkedClaims(type: String, name: String, selected: Long) =
        quality.linkedClaims(sources.currentIds(), type, name, selected)

    fun examples(type: String, offset: Int) =
        quality.examples(sources.currentIds(), type, offset).mapNotNull { item ->
            val doc = sources.find(item.documentId) ?: return@mapNotNull null
            mapOf("item" to item, "source" to "${doc.collection}/${doc.number}", "title" to doc.title)
        }

    fun overview(kind: String, offset: Int, collection: String): Map<String, Any> {
        val ids = if (collection.isBlank()) sources.currentIds() else sources.current(collection)
        return mapOf("documents" to ids.size, "counts" to quality.counts(ids),
            "items" to quality.list(ids, kind, offset),
            "types" to types.entityTypes().associate { it.id to it.name })
    }

    /** Gebruik alleen openbare velden. Een modeladvies kan zelf geen wijziging uitvoeren. */
    fun advise(id: Long): Map<String, Any>? {
        val claim = quality.claim(sources.currentIds(), id) ?: return null
        val doc = sources.find(claim.documentId) ?: return null
        val instructions = javaClass.getResource("/prompts/check-claim.txt")!!.readText()
        val input = json.writeValueAsString(mapOf("bewering" to claim.text, "velden" to doc.fields))
        val model = "gpt-6-astra"
        val answer = codex.complete(model, instructions, input)
        return mapOf("model" to model, "instructions" to instructions, "input" to input,
            "answer" to (answer ?: "Geen antwoord via het abonnement. Er is niets aangepast."))
    }

    /** Wijziging, geschiedenis en nieuwe graph zijn samen zichtbaar of worden samen teruggedraaid. */
    @Transactional
    fun apply(entity: Boolean, id: Long, change: Correction): Boolean {
        val ids = sources.currentIds()
        val changed = if (entity) {
            if (types.entityTypes().none { it.id == change.replacement }) return false
            quality.classify(ids, id, change)
        } else quality.correct(ids, id, change)
        if (changed) graph.rebuild()
        return changed
    }
}
