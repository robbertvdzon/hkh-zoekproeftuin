package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.BundleResult
import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper

@Service
@Profile("trial")
internal class BundleExperiment(
    json: ObjectMapper, codex: Codex, parser: ReadingParser, store: ReadingStore,
    private val prompts: ReadingPrompts
) {
    private val reader = BundleReader(json, codex, parser::decode, store::save)

    fun bundle(docs: List<TrialDocument>, pilot: Boolean, guided: Boolean): BundleResult {
        val instructions = prompts.bundle(docs.first().collection, guided && docs.size > 1)
        return reader.read(docs, instructions, pilot, guided)
    }
}
