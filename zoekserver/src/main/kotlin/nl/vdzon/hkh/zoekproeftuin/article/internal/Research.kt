package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.model.*
import nl.vdzon.hkh.zoekproeftuin.openrouter.RouterStream
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import java.util.concurrent.Executors
import nl.vdzon.hkh.zoekproeftuin.article.internal.model.*
import nl.vdzon.hkh.zoekproeftuin.article.internal.database.SessionRepository
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper

/** Eén vraag met vaste bronnummers. Alleen letterlijk teruggevonden citaten mogen meedoen. */
internal class Research(
    private val question: String, private val documents: List<TrialDocument>,
    private val router: RouterStream, private val json: ObjectMapper, private val send: (Update) -> Unit,
    private val topic: Topic = Topics.resolve(question,emptyList(),true),
    private val plan: QuestionPlan = QuestionAnalysis.fallback(topic),
    analysisCost: java.math.BigDecimal? = java.math.BigDecimal.ZERO,
    private val expanded: Boolean = false,
    private val compact: Map<Long,String> = emptyMap(),
    private val dynamic: Boolean = false
) {
    private val costs = mutableListOf(analysisCost)

    /** Alle leestaken en de eindredactie zijn klaar vóór deze optelling. */
    fun cost(vector: java.math.BigDecimal?): SearchCost {
        val amounts = costs + listOf(vector)
        return SearchCost(amounts.filterNotNull().sumOf { it }, amounts.none { it == null })
    }

    private val originals = documents.mapIndexed { i, doc -> mapOf("bron" to i+1, "velden" to doc.fields) }
    private fun instructions(name: String) = requireNotNull(javaClass.getResource("/article/$name.txt")).readText()

    private val rules = instructions("rules")

    private fun generate(prompt: String, additional: Any, limit: Int, indices: List<Int> = documents.indices.toList(), edit: Boolean = false, reading: Boolean = false, accept: (JsonNode) -> Unit) {
        val input = mapOf("vraag" to question, "bronnen" to indices.map { index ->
            val text = compact[documents[index].id]
            if (reading && text != null) mapOf("bron" to index+1,"compact" to text) else originals[index]
        }, "context" to additional)
        val records = JsonRecords(json,accept)
        var price: java.math.BigDecimal? = null
        try {
            price = router.fragments(rules+"\n"+prompt, json.writeValueAsString(input), limit, edit, records::append)
        } finally {
            synchronized(costs) { costs.add(price) }
        }
        records.finish()
    }

    internal fun proof(row: JsonNode): Passage? {
        val number = row.path("bron").asInt(0)
        val fields = documents.getOrNull(number-1)?.fields ?: return null
        val quote = row.path("citaat").asString("").trim()
        if (quote.length !in 10..500) return null
        val field = fields.entries.firstOrNull { quote in it.value } ?: return null
        return Passage(number,field.key,quote).withContext(fields)
    }

    private val confirmed = mutableListOf<Fact>()

    /** Alleen letterlijke tekst uit dezelfde documentversie. Behoud het exacte citaat apart. */
    private fun Passage.withContext(fields: Map<String,String>): Passage {
        val excerpts = linkedMapOf<String,String>()
        val original = fields.getValue(field)
        val start = original.indexOf(quote)
        if (original.length > quote.length) {
            excerpts[field] = original.substring(maxOf(0,start-160), minOf(original.length,start+quote.length+160))
        }
        for (key in listOf("description","photo_date","date","street","place","title")) {
            val text = fields[key] ?: continue
            if (key != field && text.isNotBlank() && text != quote) excerpts[key] = text.take(420)
        }
        return copy(context = excerpts)
    }

    fun confirmedFacts(): List<Fact> = confirmed.toList()

    fun verify(proposal: String?) {
        if (topic.residents) {
            send(Update("scope", "Het archief toont historische bewoning. Wie er nu woont is hiermee niet vast te stellen."))
            return
        }
        if (!plan.concrete) return
        if (topic.office != null && documents.none { doc ->
                doc.fields.values.any { Tenure.interval(it) != null && Tenure.mentions(topic,it) }
            }) return noTerm()
        var baseline = proposal
        val seen = mutableSetOf<Pair<Int,String>>()
        val quotes = mutableSetOf<String>()
        val readings = mutableListOf<String>()
        var summary = ""
        val prompt = instructions("verify") + if (topic.office != null) "\n"+instructions("verify-tenure") else ""
        generate(prompt,proposal.orEmpty(),2500) { row ->
            if (row.has("kern")) {
                summary = row.path("kern").asString("").trim()
                return@generate
            }
            val evidence = proof(row) ?: return@generate
            val result = row.path("uitkomst").asString("")
            val answer = row.path("antwoord").asString("").trim()
            if (result !in setOf("bevestigd","afwijkend") || answer.isEmpty()) return@generate
            if (topic.office != null && !Tenure.supports(topic,evidence.quote,answer)) return@generate
            if (plan.subject != null && !Topics.mentions(evidence.quote, plan.subject)) return@generate
            if (!EvidenceRules.relevant(topic,baseline,answer,evidence.quote)) return@generate
            if (baseline == null && result != "bevestigd") return@generate
            if (!quotes.add(evidence.quote.lowercase().filter { it.isLetterOrDigit() })) return@generate
            if (baseline == null && result == "bevestigd") baseline = answer
            val verdict = compareYears(baseline.orEmpty(),answer,evidence.quote,result)
            if (!seen.add(evidence.source to verdict)) return@generate
            if (verdict != "gedeeltelijk") readings.add(answer)
            if (verdict == "bevestigd" && answer.length <= 500) confirmed.add(Fact(answer, evidence))
            send(Update("check",mapOf("verdict" to verdict,"answer" to answer,"proof" to evidence)))
        }
        if (topic.office != null && baseline == null) return noTerm()
        send(Update("verified", true))
        if (seen.any { it.second == "afwijkend" } && readings.distinct().size > 1 &&
            summary.length in 12..500 && EvidenceRules.sameYears(summary, readings)) {
            send(Update("summary", summary))
        }
    }

    private fun noTerm() = send(Update("scope",
        "In deze selectie is geen volledige ambtsperiode aangetoond. Een vermelding op één datum bewijst alleen dat moment."))

    internal fun compareYears(baseline: String, answer: String, quote: String, verdict: String) =
        EvidenceRules.compare(baseline,answer,quote,verdict)

    var checkedArticle: List<Paragraph> = emptyList()
        private set
    var articleFacts: List<Fact> = emptyList()
        private set

    fun adjust(paragraphs: List<Paragraph>, previous: List<Fact>, request: String, tasks: List<EditTask> = emptyList()) {
        val changes = ArticleChanges(paragraphs, previous)
        val input = mapOf("wijziging" to request,
            "onderdelen" to tasks.map { task -> mapOf("wens" to task.label,
                "vindplaatsen" to EditSources.excerpts(documents,task.term)) },
            "artikel" to paragraphs.mapIndexed { i, p -> mapOf("nummer" to i+1, "inhoud" to p) },
            "feiten" to previous.mapIndexed { i, f -> mapOf("nummer" to i+1, "inhoud" to f) })
        var rejected = 0
        var accepted = 0
        generate(instructions("adjust"), input, 4200, edit = true) { row ->
            // Eén ongeldig voorstel mag de stream en de kostenregistratie niet afbreken.
            try {
                changes.apply(row, additionalFact(row))
            } catch (error: IllegalArgumentException) {
                rejected++
                send(Update("rejected", error.message ?: "Ongeldige wijziging"))
                return@generate
            }
            if (!row.path("onvoldoende").asBoolean(false)) send(Update("proposed", ++accepted))
        }
        val draft = changes.result()
        if (draft != paragraphs) resume(PendingAudit(draft, changes.facts, request, originals = changes.originalsByPosition(), tasks = tasks))
        else require(rejected == 0) { "Geen geldige wijzigingen" }
    }

    private fun additionalFact(row: JsonNode): Fact? {
        val extra = row.path("nieuw")
        if (extra.isMissingNode || extra.isNull) return null
        val text = extra.path("feit").asString("").trim()
        require(text.length in 1..600) { "Nieuw feit ontbreekt of is te lang" }
        val passage = proof(extra) ?: requireNotNull(originalSpacing(extra)) {
            "Citaat niet letterlijk gevonden in de opgegeven bron"
        }
        return Fact(text, passage)
    }

    /** Herstel alleen witruimte uit de bron. Bewaar altijd de letterlijke passage. */
    private fun originalSpacing(extra: JsonNode): Passage? {
        val number = extra.path("bron").asInt(0)
        val fields = documents.getOrNull(number - 1)?.fields ?: return null
        val quote = extra.path("citaat").asString("").trim()
        if (quote.length !in 10..500) return null
        val whitespace = Regex("""[\s\p{Z}]+""")
        val pattern = Regex(quote.split(whitespace).joinToString(whitespace.pattern) { Regex.escape(it) })
        for ((key, value) in fields) {
            val literal = pattern.find(value)?.value ?: continue
            if (literal.length in 10..500) return Passage(number, key, literal).withContext(fields)
        }
        return null
    }

    /** Alleen zinnen met een letterlijk citaat en een positief tweede oordeel komen in de chat. */
    fun discuss(reading: Reading, message: String): Turn {
        val candidates = mutableListOf<Fact>()
        val context = mapOf("bericht" to message, "gesprek" to reading.conversation,
            "artikel" to reading.paragraphs, "feiten" to reading.facts)
        generate(instructions("chat"),context,3600,edit=true) { row ->
            val proof = proof(row) ?: originalSpacing(row) ?: return@generate
            val text = row.path("antwoord").asString("").trim()
            if (text.length in 1..700 && candidates.size < 6) candidates.add(Fact(text,proof))
        }
        if (candidates.isEmpty()) return Turn(message,emptyList())
        send(Update("audit", candidates.size))
        val approved = mutableSetOf<Int>()
        val numbered = candidates.mapIndexed { i,f -> mapOf("nummer" to i+1,"antwoord" to f) }
        generate(instructions("chat-review"),mapOf("bericht" to message,"antwoorden" to numbered),
            1800,indices=emptyList(),edit=true) { row ->
            if (row.path("gedekt").isBoolean && row.path("gedekt").asBoolean())
                approved.add(row.path("nummer").asInt(0))
        }
        return Turn(message,candidates.filterIndexed { i,_ -> i+1 in approved })
    }

    fun write(previous: List<Fact> = emptyList(), checkpoint: SessionRepository? = null, job: java.util.UUID? = null) {
        val saved = if (job != null) checkpoint?.read(job,"findings",Findings::class.java) else null
        val facts = if (saved != null && saved.documents == documents.map { it.id }) {
            saved.facts.forEach { send(Update("fact",it)) }
            synchronized(costs) { costs.addAll(saved.costs) }
            saved.facts
        } else {
            val result = extract(previous)
            if (job != null) checkpoint?.save(job,"findings",Findings(result,synchronized(costs) { costs.drop(1) },documents.map { it.id }))
            result
        }
        if (facts.isNotEmpty()) send(Update("writing",facts.size))
        val draft = if (facts.isEmpty()) emptyList() else compose(facts, opening)
        if (draft.isEmpty()) send(Update("empty",true)) else audit(facts,draft)
    }

    // Alleen een open vraag met genoeg bewijs krijgt een lang artikel.
    private val extensive = !topic.residents && !plan.concrete

    private val factLimit = if (extensive) 16 else 10

    private val guidance = when {
        topic.office != null -> instructions("tenure")
        topic.residents -> instructions("residents")
        plan.concrete -> instructions("focused")
        expanded -> instructions("expand")
        topic.history -> "Vertel de ontwikkeling door de tijd in duidelijke perioden. Vermijd sprongen terug in de tijd. Zoek keerpunten, jaartallen, betrokkenen en verrassende details."
        extensive -> instructions("background")
        else -> "Beantwoord de precieze vraag eerst. Kies daarna alleen achtergrond die het antwoord verduidelijkt."
    }

    /** Verdeel hele documenten naar lengte. De nummers blijven gelijk in alle deelonderzoeken. */
    private fun groups(): List<List<Int>> {
        val sizes = documents.map { doc -> compact[doc.id]?.length ?: doc.fields.values.sumOf { it.length } }
        val readers = if (dynamic) (sizes.sum()+14999)/15000 else (documents.size+6).div(7)
        val groups = List(readers.coerceIn(1,4)) { mutableListOf<Int>() }
        for (index in documents.indices.sortedByDescending { sizes[it] }) {
            groups.minBy { group -> group.sumOf { sizes[it] } }.add(index)
        }
        return groups.filter { it.isNotEmpty() }
    }

    private var opening: Paragraph? = null

    private fun extract(previous: List<Fact>): List<Fact> {
        val facts = previous.toMutableList()
        facts.forEach { send(Update("fact", it)) }
        Executors.newVirtualThreadPerTaskExecutor().use { pool ->
            val started = java.util.concurrent.atomic.AtomicBoolean()
            val tasks = groups().map { group -> pool.submit {
                val onFact: () -> Unit = {
                    if (dynamic && extensive && facts.size >= 3 && facts.map { it.proof.source }.distinct().size > 1 && started.compareAndSet(false,true)) {
                        val first = facts.toList()
                        openingTask = pool.submit<Paragraph?> { introduction(first) }
                    }
                }
                readWithFallback(group, facts, previous, onFact)
            } }
            val failures = tasks.count { runCatching { it.get() }.isFailure }
            if (failures > 0) send(Update("partial",failures))
            check(failures < tasks.size)
            opening = openingTask?.get()
        }
        return facts
    }

    @Volatile private var openingTask: java.util.concurrent.Future<Paragraph?>? = null

    private fun introduction(first: List<Fact>): Paragraph? {
        var lead: Paragraph? = null
        try {
            val input = first.mapIndexed { i,f -> mapOf("nummer" to i+1, "feit" to f) }
            generate(instructions("opening"),input,900,indices=emptyList(),edit=true) { row ->
                val refs = row.path("feiten").toList().map { it.asInt() }.distinct()
                val text = row.path("alinea").asString("").trim()
                if (lead == null && text.isNotEmpty() && refs.isNotEmpty() && refs.all { it in 1..first.size }) {
                    lead = Paragraph(text,refs)
                    send(Update("paragraph",lead!!))
                }
            }
        } catch (failure: Exception) {
            if (failure is InterruptedException) throw failure
            org.slf4j.LoggerFactory.getLogger(javaClass).warn("stap=inleiding fout={}", failure.javaClass.simpleName)
        }
        return lead
    }

    /** Een parafrase is onvoldoende. Probeer de originelen bij een lege of afgebroken lezing. */
    private fun readWithFallback(group: List<Int>, facts: MutableList<Fact>, previous: List<Fact>, onFact: () -> Unit) {
        try {
            readGroup(group, facts, previous, true, onFact)
            if (!dynamic || group.none { documents[it].id in compact }) return
            if (synchronized(facts) { facts.any { it.proof.source-1 in group && it !in previous } }) return
        } catch (failure: Exception) {
            if (!dynamic || failure is InterruptedException || Thread.currentThread().isInterrupted) throw failure
            org.slf4j.LoggerFactory.getLogger(javaClass).warn("stap=herlezen fout={}", failure.javaClass.simpleName)
        }
        // Een uitgelopen antwoord opnieuw in kleinere delen lezen voorkomt dezelfde afbreking.
        for (part in group.chunked((group.size + 1) / 2)) {
            val known = synchronized(facts) { facts.toList() }
            readGroup(part, facts, known, false, onFact)
        }
    }

    private fun readGroup(group: List<Int>, facts: MutableList<Fact>, previous: List<Fact>, useCompact: Boolean, onFact: () -> Unit) {
        val base = instructions("facts").replace("{focus}", guidance)
            .replace("{limit}", factLimit.toString())
        val prompt = (if (dynamic) base.replace("maximaal $factLimit unieke feiten over het gevraagde onderwerp. Stop daarna.",
            "unieke feiten over het hoofdonderwerp. Kies eerst de kern. Bundel details over hetzelfde voorval. Vermijd herhaling en rond tijdig af.") else base) +
            if (!useCompact || compact.isEmpty()) "" else "\nBij compact komen citaten uitsluitend uit de letterlijke passages onderaan."
        val known = previous.filter { it.proof.source - 1 in group }
        generate(prompt,known,if (dynamic && extensive) 6400 else if (extensive) 4400 else 3000,group,reading=useCompact) { row ->
            val text = row.path("feit").asString("").trim()
            val evidence = proof(row) ?: originalSpacing(row) ?: return@generate
            if (text.isEmpty() || evidence.source-1 !in group) return@generate
            if (topic.office != null && !Tenure.mentions(topic,evidence.quote)) return@generate
            if (topic.residents) {
                val street = documents[evidence.source-1].fields["street"].orEmpty()
                val person = row.path("persoon").asString("").trim()
                if (!EvidenceRules.resident(topic,person,evidence.quote,street)) return@generate
            }
            synchronized(facts) {
                if ((!dynamic && facts.size >= 4 * factLimit) || facts.any { it.text == text || (it.proof.source == evidence.source && it.proof.quote == evidence.quote) }) return@generate
                facts.add(Fact(text,evidence))
                send(Update("fact",facts.last()))
                onFact()
            }
        }
    }

    /** Bij minder vondsten telt ook de spreiding over bronrecords mee. */
    internal fun supportsLongArticle(facts: Int, sources: Int) =
        facts >= 20 || (facts >= 12 && sources >= 4)

    private fun compose(facts: List<Fact>, lead: Paragraph?): List<Paragraph> {
        val draft = listOfNotNull(lead).toMutableList()
        val sources = facts.map { it.proof.source }.distinct().size
        val format = if (extensive && !expanded && supportsLongArticle(facts.size,sources)) "chronicle" else "compose"
        val focus = when {
            topic.office != null -> instructions("office-article")
            topic.residents -> "Beschrijf uitsluitend gedocumenteerde historische bewoning. Trek geen conclusies over huidige bewoners."
            else -> guidance
        }
        val base = instructions(format).replace("{focus}", focus) +
            if (plan.concrete) "\nSchrijf twee tot vier korte alinea’s. Beantwoord de vraag direct." else ""
        val prompt = if (!dynamic) base else base
            .replace("tot circa 1100 woorden in maximaal twaalf alinea’s", "naar verhouding van de beschikbare feiten") +
            if (lead == null) "" else "\nDe eerste alinea is al getoond. Schrijf alleen het vervolg. Herhaal deze tekst niet: " + json.writeValueAsString(lead)
        val numbered = facts.mapIndexed { i,fact -> mapOf("nummer" to i+1, "feit" to fact) }
        generate(prompt,numbered,9000,indices=emptyList(),edit=true) { row ->
            val text = row.path("alinea").asString("").trim()
            val refs = row.path("feiten").toList().map { it.asInt() }.distinct()
            if (text.isBlank() || refs.isEmpty() || refs.any { it !in 1..facts.size }) return@generate
            if ((!dynamic && draft.size >= 12) || draft.any { it.text == text }) return@generate
            draft.add(Paragraph(text,refs,row.path("kop").asString("").take(100)))
            send(Update("paragraph",draft.last()))
        }
        return draft
    }

    var pending: PendingAudit? = null
        private set

    private fun audit(facts: List<Fact>, draft: List<Paragraph>, request: String? = null) =
        resume(PendingAudit(draft, facts, request))

    internal fun resume(state: PendingAudit) {
        val (draft, facts, request) = state
        val changed = (1..draft.size).filter { draft[it-1] != state.originals[it] }
        send(Update("audit", changed.size))
        val checked = state.checked.toMutableMap()
        var short = state.short
        var questions = emptyList<String>()
        val remaining = changed.filterNot(checked::containsKey)
        for (group in remaining.chunked(5)) {
            for (attempt in 1..2) {
                val missing = group.filterNot(checked::containsKey)
                if (missing.isEmpty()) break
                if (attempt == 2) send(Update("retry", missing.size))
                try {
                    reviewGroup(state, missing) { row ->
                        if (row.has("vragen") && !row.has("nummer")) {
                            questions = row.path("vragen").toList().map { it.asString("") }.filter { it.length in 4..200 }.take(3)
                            return@reviewGroup
                        }
                        val change = revision(row, draft, facts.size) ?: return@reviewGroup
                        if (change.paragraph !in missing || checked.putIfAbsent(change.paragraph, change) != null) return@reviewGroup
                        if (plan.concrete && change.paragraph == 1) {
                            val lead = row.path("kern").asString("").trim()
                            if (lead.length in 12..350 && change.replacement.startsWith(lead) && lead.last() in ".!?") short = lead
                        }
                        send(Update("revision", change))
                    }
                } catch (failure: Exception) {
                    if (failure is InterruptedException || Thread.currentThread().isInterrupted) throw failure
                    org.slf4j.LoggerFactory.getLogger(javaClass).warn("stap=broncontrole poging={} fout={}", attempt, failure.javaClass.simpleName)
                }
            }
            if (!group.all(checked::containsKey)) {
                pending = state.copy(checked = checked.toMap(), short = short)
                send(Update("incomplete", changed.size - checked.size))
                error("Onvolledige broncontrole")
            }
        }
        pending = null
        checkedArticle = draft.mapIndexedNotNull { i, part ->
            val original = state.originals[i+1]
            if (part == original) return@mapIndexedNotNull original
            val change = checked.getValue(i+1)
            if (change.replacement.isBlank()) original
            else part.copy(text = change.replacement, facts = change.facts)
        }
        articleFacts = facts
        short?.let { send(Update("conclusion", it)) }
        send(Update("reviewed", questions))
    }

    /** Vergelijk het daadwerkelijk gecontroleerde resultaat met de invoer, per deelwens. */
    fun reportEdit(request: String, before: List<Paragraph>, tasks: List<EditTask>) {
        val parts = tasks.ifEmpty { listOf(EditTask(1,request,"")) }
        val after = checkedArticle.ifEmpty { before }
        val added = after.map { it.text } - before.map { it.text }.toSet()
        val removed = before.map { it.text } - after.map { it.text }.toSet()
        val input = mapOf("verzoek" to request,"onderdelen" to parts,"voor" to removed,"na" to added)
        val results = parts.associate { it.id to mapOf("label" to it.label,"status" to "Niet aangetoond",
            "detail" to "Geen passende nieuwe tekst vastgesteld.") }.toMutableMap()
        try {
            generate(instructions("edit-result"),input,1800,indices=emptyList()) { row ->
                val id = row.path("id").asInt(0)
                val label = parts.firstOrNull { it.id == id }?.label ?: return@generate
                val quote = row.path("fragment").asString("").trim()
                val found = supportsEdit(label,quote,added,before)
                val status = when {
                    !found -> "Niet aangetoond"
                    row.path("deels").asBoolean(false) -> "Deels gelukt"
                    else -> "Gelukt"
                }
                results[id] = mapOf("label" to label,"status" to status,
                    "detail" to if (found) quote else "Geen passende nieuwe tekst vastgesteld.")
            }
        } catch (_: Exception) {
            send(Update("rejected","De controle per onderdeel is onderbroken."))
        }
        send(Update("editResults",results.values.toList()))
    }

    private fun reviewGroup(state: PendingAudit, numbers: List<Int>, accept: (JsonNode) -> Unit) {
        val prompt = instructions("audit").replace("{count}", numbers.size.toString()) + when {
            state.request != null -> "\n" + instructions("edit-review")
            plan.concrete -> "\n" + instructions("short-review")
            else -> ""
        }
        val input = mapOf(
            "feiten" to state.facts.mapIndexed { i,f -> mapOf("feitnummer" to i+1, "inhoud" to f) },
            "redactiewens" to state.request,
            "overigeKoppen" to state.draft.filterIndexed { i,_ -> i+1 !in numbers }.map { it.heading },
            "concept" to numbers.map { number ->
                val part = state.draft[number-1]
                buildMap<String,Any> {
                    put("nummer",number)
                    if (part.heading.isNotBlank()) put("kop",part.heading)
                    put("tekst",part.text)
                    put("feiten",part.facts)
                }
            }
        )
        generate(prompt, input, 6500, edit = true, accept = accept)
    }

    private fun revision(row: JsonNode, draft: List<Paragraph>, count: Int): Revision? {
        val number = row.path("nummer").asInt(0)
        val original = draft.getOrNull(number-1) ?: return null
        val unchanged = row.path("ongewijzigd").asBoolean(false)
        if (unchanged && row.has("tekst")) return null
        if (!unchanged && !row.path("tekst").isString) return null
        val text = if (unchanged) original.text else row.path("tekst").asString().trim()
        val refs = row.path("feiten").toList().map { it.asInt() }.distinct()
        val reason = row.path("reden").asString("")
        if (reason.isBlank()) return null
        // Een ontbrekende tussenkop is geen inhoudelijk oordeel. Vraag bij zo’n
        // afwijzing opnieuw om controle en keur de tekst nooit zelf goed.
        if (text.isEmpty() && original.heading.isBlank() &&
            Regex("""(?i)\b(?:tussen)?kop(?:je)?\b|titel|heading""").containsMatchIn(reason)) return null
        if (text.isEmpty()) return Revision(number,"",reason,emptyList())
        if (text == original.text && refs.isEmpty()) return Revision(number,text,reason,original.facts)
        if (refs.isEmpty() || refs.any { it !in 1..count }) return null
        return Revision(number,text,reason,refs)
    }
}

/** Een melding over ontbrekende informatie is geen nieuwe historische bijzonderheid. */
internal fun supportsEdit(label: String, quote: String, added: List<String>, before: List<Paragraph>): Boolean {
    if (quote.length < 5 || added.none { quote in it } || before.any { quote in it.text }) return false
    val asksForMore = Regex("""(?i)\b(meer|extra|uitbreid\w*|uitgebreider)\b""").containsMatchIn(label)
    val missing = Regex("""(?i)\b(?:vermeldt? geen|noemt geen|niet bekend|onbekend|ontbreekt|geen verdere|niet vermeld)\b""")
    return !asksForMore || !missing.containsMatchIn(quote)
}
