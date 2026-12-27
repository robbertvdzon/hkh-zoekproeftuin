package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.internal.model.EditPlan
import nl.vdzon.hkh.zoekproeftuin.article.internal.model.EditTask
import nl.vdzon.hkh.zoekproeftuin.article.model.*
import nl.vdzon.hkh.zoekproeftuin.openrouter.RouterStream
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import tools.jackson.databind.ObjectMapper
import nl.vdzon.hkh.zoekproeftuin.source.model.TrialDocument
import java.math.BigDecimal

/** Splits tekst en beeld. Een extra foto heeft een eigen verwijzing naar de beeldbank. */
internal class EditPlanner(private val router: RouterStream, private val json: ObjectMapper,
                           private val sources: TrialSources, private val photos: PhotoLinks) {
    fun analyse(request: String, send: (Update) -> Unit): EditPlan {
        val lines = mutableListOf<String>()
        val prompt = requireNotNull(javaClass.getResource("/article/edit-plan.txt")).readText()
        var cost: BigDecimal? = null
        return try {
            cost = router.lines(prompt, request, 900, lines::add)
            readEdit(request, lines, json)
        } catch (_: Exception) {
            send(Update("rejected", "Beeldverzoek niet herkend. De tekstredactie krijgt je volledige verzoek."))
            EditPlan(request, tasks = listOf(EditTask(1,request,"")))
        } finally {
            send(Update("cost", SearchCost(cost ?: BigDecimal.ZERO, cost != null)))
        }
    }

    fun illustrate(plan: EditPlan, subject: String?, send: (Update) -> Unit) {
        if (plan.image.isEmpty()) return
        send(Update("imagePlan", plan))
        if (plan.remove || subject.isNullOrBlank()) return
        if (plan.early) {
            val photos = earlyPhotos(sources.search(subject,0),subject)
            for ((year,doc) in photos.take(plan.amount+5)) {
                val caption = doc.fields["description"].orEmpty().substringBefore("<br").substringBefore(". ")
                offer(Reference(0,doc.collection,doc.number,"$year · ${caption.ifBlank { doc.title ?: subject }}".take(180)),send)
            }
            return
        }
        if (plan.image == "*") return
        val candidates = sources.search(plan.image, 0).filter { doc ->
            doc.collection == "beeldbank" && doc.fields.values.any { Topics.mentions(it, subject) } &&
                imageCaption(doc.title, doc.fields["description"], plan.image) != null
        }.sortedBy { imageCaption(it.title,it.fields["description"],plan.image)?.indexOf(plan.image,ignoreCase=true) }
        for (doc in candidates.take(plan.amount + 5)) {
            val caption = imageCaption(doc.title,doc.fields["description"],plan.image) ?: continue
            val ref = Reference(0,doc.collection,doc.number,caption.take(180))
            offer(ref,send)
        }
    }

    private fun offer(ref: Reference, send: (Update) -> Unit) {
        val photo = runCatching { photos.find(ref) }.getOrNull() ?: return
        send(Update("illustration", mapOf("reference" to ref, "url" to photo.url)))
    }
}

internal fun readEdit(request: String, lines: List<String>, json: ObjectMapper): EditPlan {
    val plans = mutableListOf<EditPlan>()
    val records = JsonRecords(json) { plans.add(parseEdit(request,it)) }
    lines.forEach(records::append)
    records.finish()
    return plans.single()
}

internal fun earlyPhotos(docs: List<TrialDocument>, subject: String): List<Pair<Int,TrialDocument>> {
    val year = Regex("""\b(?:18|19|20)\d{2}\b""")
    val dated = docs.filter { it.collection == "beeldbank" }.mapNotNull { doc ->
        val description = doc.fields["description"].orEmpty()
        if (!Topics.mentions(description.take(200),subject) && !Topics.mentions(doc.title.orEmpty(),subject)) return@mapNotNull null
        val dates = year.findAll(doc.fields["photo_date"].orEmpty()).map { it.value }.distinct().toList()
        val date = dates.singleOrNull() ?: return@mapNotNull null
        if (year.findAll(description).any { it.value != date }) return@mapNotNull null
        date.toInt() to doc
    }.sortedBy { it.first }
    return dated.takeWhile { it.first <= dated.first().first + 10 }
}

// Een losse vermelding verderop kan gaan over wat pas later op die plek stond.
internal fun imageCaption(title: String?, description: String?, term: String): String? {
    val opening = description.orEmpty().split(Regex("""(?i)<br\s*/?>|[.!?]\s"""), limit = 2).first().trim()
    return listOfNotNull(title, opening).firstOrNull { it.contains(term, ignoreCase = true) }
}

/** De tekstredactie ontvangt altijd de originele wens. Een parafrase uit het
 * model mag een onafhankelijk herkende fotowens niet ongeldig maken. */
internal fun parseEdit(request: String, row: tools.jackson.databind.JsonNode): EditPlan {
    val tasks = row.path("onderdelen").takeIf { it.isArray }?.mapNotNull { item ->
        val label = item.path("wens").asString("").trim().take(180)
        val term = item.path("zoekterm").asString("").trim()
        if (label.isBlank()) null else label to term.takeIf { it.length in 3..70 && request.contains(it,true) }.orEmpty()
    }.orEmpty().distinct().mapIndexed { i, (label,term) -> EditTask(i+1,label,term) }
    val hasText = tasks.isNotEmpty() || row.path("tekst").asString("").isNotBlank()
    val remove = row.path("actie").asString("") == "verwijderen"
    val image = row.path("beeld").asString("").trim()
    val general = Regex("""(?i)\b(?:meer|extra|minder)\s+(?:foto['’]?s|afbeeldingen|illustraties)\s*(?:[,.!?]|en\b|$)""")
        .containsMatchIn(request)
    val early = !remove && image.isNotBlank() && Regex("""(?i)\b(?:foto['’]?s?|afbeeldingen)\b[^,.;]{0,40}\b(?:het begin|de beginjaren|de eerste jaren|de oprichting)\b""").containsMatchIn(request)
    val subject = when {
        early -> "de beginjaren"
        general -> "*"
        image == "*" || image.isEmpty() -> image
        image.length in 3..80 && request.contains(image,true) -> image
        else -> ""
    }
    require(hasText || subject.isNotEmpty())
    val keyword = row.path("zoekterm").asString("").trim().takeIf {
        it.length in 4..70 && request.contains(it,true)
    }.orEmpty()
    val amount = row.path("aantal").asInt(2).coerceIn(1,if (remove) 24 else 5)
    val parts = if (hasText && tasks.isEmpty()) listOf(EditTask(1,request,keyword)) else tasks
    return EditPlan(if (hasText) request else "", subject, amount, keyword, remove, parts, early)
}
