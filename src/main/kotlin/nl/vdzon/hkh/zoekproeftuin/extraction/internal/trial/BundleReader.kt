package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import tools.jackson.databind.ObjectMapper
import java.util.UUID
import kotlin.time.TimeSource

/** Een modelaanroep per groep. Controleer en bewaar ieder antwoord alleen bij zijn eigen bron. */
internal class BundleReader(
    private val json: ObjectMapper, private val codex: Codex,
    private val decode: (TrialDocument, String) -> CheckedReading?,
    private val save: (Attempt, CheckedReading) -> String?
) {
    fun read(docs: List<TrialDocument>, prompt: String, pilot: Boolean, guided: Boolean = false): BundleResult {
        val inputs = docs.map { modelInput(json, it) }
        val input = inputs.joinToString(",", "[", "]") { it.removeSurrounding("[", "]") }
        require(input.length <= 24000 || docs.size == 1)
        val model = "gpt-6.1-terra"
        val start = TimeSource.Monotonic.markNow()
        val answer = checkNotNull(codex.complete(model, prompt, input)) { "Geen Codex-antwoord" }
        val ms = start.elapsedNow().inWholeMilliseconds
        val replies = repliesById(json, answer.text, docs.map { it.id }.toSet())
        val key = UUID.randomUUID().toString()
        val accepted = mutableListOf<BundleItem>()
        for ((i, doc) in docs.withIndex()) {
            val raw = replies[doc.id] ?: continue
            val checked = decode(doc, raw) ?: continue
            val reading = checked.reading
            if (docs.size > 1 && !safeBundleItem(doc, checked, docs)) continue
            if (!pilot) {
                val snapshot = json.writeValueAsString(mapOf(
                    "instructions" to prompt, "input" to inputs[i], "bundleId" to key,
                    "bundleDocuments" to docs.map { it.id }, "bundleInput" to input,
                    "bundleInputTokens" to answer.inputTokens, "bundleOutputTokens" to answer.outputTokens,
                    "bundleCachedTokens" to answer.cachedTokens, "bundleMs" to ms
                ))
                // Verdeel de gemeten kosten gelijkmatig, zodat sommen de aanroep maar één keer tellen.
                fun share(total: Long?) = total?.let { it / docs.size + if (i < it % docs.size) 1 else 0 }
                save(Attempt(doc.id, model, if (guided) "bundle-2" else "bundle-1", snapshot, raw, share(answer.inputTokens),
                    share(answer.outputTokens), requireNotNull(share(ms)), null), checked)
            }
            accepted.add(BundleItem(doc.id, reading.claims.size, checked.claimProof.count { it.status == "volledig" },
                reading.entities.map { it.name }, reading.summary, reading.compressed))
        }
        return BundleResult(ms, answer.inputTokens, answer.outputTokens, answer.cachedTokens, accepted,
            docs.map { it.id } - accepted.map { it.id }.toSet())
    }
}

internal fun repliesById(json: ObjectMapper, raw: String, allowed: Set<Long>): Map<Long, String> {
    val root = try {
        json.readTree(raw.trim().removePrefix("```json").removeSuffix("```"))
    } catch (_: RuntimeException) { return emptyMap() }
    val nodes = if (root.isArray) root.toList() else listOf(root)
    if (nodes.any { !it.path("id").isIntegralNumber || it.path("id").asLong() !in allowed }) return emptyMap()
    return nodes.groupBy { it.path("id").asLong() }.filterValues { it.size == 1 }
        .mapValues { json.writeValueAsString(it.value.single()) }
}

/** Vermijd vermenging tussen bronnen. Twijfelgevallen worden opnieuw los gelezen. */
internal fun safeBundleItem(doc: TrialDocument, result: CheckedReading, group: List<TrialDocument>): Boolean {
    val r = result.reading
    if (r.claims.isEmpty() || result.proof.values.any { it.status != "volledig" }) return false
    val own = doc.fields.values.joinToString(" ")
    val output = listOf(r.summary, r.compressed) + r.entities.map { it.name } +
        r.claims.map { it.text } + r.stories.map { it.text }
    val other = group.filter { it.id != doc.id }.flatMap { it.fields.values }.joinToString(" ")
    return output.none { text -> distinctive.findAll(text).any {
        !own.contains(it.value, true) && other.contains(it.value, true)
    } }
}

private val distinctive = Regex("""\b(?:[A-ZÀ-Þ][\p{L}-]{3,}|[12]\d{3})\b""")
