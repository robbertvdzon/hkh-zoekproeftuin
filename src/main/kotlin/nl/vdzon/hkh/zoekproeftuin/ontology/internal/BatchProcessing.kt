package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.collections.CollectionExtractor
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.RunRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.BatchInput
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.BatchSource
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Job
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.PromptType
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Run
import nl.vdzon.hkh.zoekproeftuin.source.PublicSources
import tools.jackson.databind.ObjectMapper

/** Houd de wachtrijvolgorde aan. Bronnen zonder vrije tekst vullen geen plek bij Terra. */
internal class BatchProcessing(
    private val runs: RunRepository, private val sources: PublicSources,
    private val classification: Classification, private val json: ObjectMapper
) {
    fun next(run: Run): List<BatchSource> {
        val batch = mutableListOf<BatchSource>()
        var texts = 0
        for (position in run.nextPosition..run.progress.planned) {
            val id = runs.pendingSourceId(position)
            val source = requireNotNull(sources.findPublicText(id, true))
            val fields = CollectionExtractor.forCollection(source.collection).extractMetadata(source)
            batch.add(BatchSource(position, source, fields))
            if (source.text.isNotBlank()) texts++
            if (texts == 20) break
        }
        return batch
    }

    fun input(batch: List<BatchSource>): BatchInput {
        val texts = batch.filter { it.source.text.isNotBlank() }.map { it.publicInput() }
        val rules = texts.map { it.collection }.distinct().associateWith {
            CollectionExtractor.forCollection(it).instructions()
        }
        return BatchInput(classification.types().map(::PromptType), rules, texts)
    }

    /** Controleer de hele nummering vóór opslag. Een verkeerd citaat blijft een lokale afwijzing. */
    fun apply(job: Job, content: String) {
        val expected = job.batch.filter { it.source.text.isNotBlank() }.map { it.position }
        val results = json.readTree(content).path("results")
        require(results.isArray && results.size() == expected.size)
        val answers = results.associateBy { it.path("position").asInt() }
        require(answers.keys == expected.toSet())
        var offset = 0
        for (entry in job.batch) {
            classification.storeFields(entry.source.id, entry.fields)
            val answer = answers[entry.position]
            if (answer != null) {
                val sourceJob = job.copy(source = entry.source)
                classification.apply(sourceJob, json.writeValueAsString(answer), offset)
                offset += answer.path("hits").size()
            }
            runs.markProcessed(entry.position)
            runs.recordGrowth(entry.position)
        }
    }
}
