package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.internal.model.EditPlan
import nl.vdzon.hkh.zoekproeftuin.article.model.*
import nl.vdzon.hkh.zoekproeftuin.openrouter.RouterStream
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import tools.jackson.databind.ObjectMapper
import java.math.BigDecimal

/** Splits tekst en beeld. Een extra foto heeft een eigen verwijzing naar de beeldbank. */
internal class EditPlanner(private val router: RouterStream, private val json: ObjectMapper,
                           private val sources: TrialSources, private val photos: PhotoLinks) {
    fun analyse(request: String, send: (Update) -> Unit): EditPlan {
        val lines = mutableListOf<String>()
        val prompt = requireNotNull(javaClass.getResource("/article/edit-plan.txt")).readText()
        var cost: BigDecimal? = null
        return try {
            cost = router.lines(prompt, request, 400, lines::add)
            parseEdit(request, json.readTree(lines.joinToString("\n")))
        } catch (_: Exception) {
            send(Update("rejected", "Beeldverzoek niet herkend. De tekstredactie krijgt je volledige verzoek."))
            EditPlan(request)
        } finally {
            send(Update("cost", SearchCost(cost ?: BigDecimal.ZERO, cost != null)))
        }
    }

    fun illustrate(plan: EditPlan, subject: String?, send: (Update) -> Unit) {
        if (plan.image.isEmpty()) return
        send(Update("imagePlan", plan))
        if (plan.remove || plan.image == "*" || subject.isNullOrBlank()) return
        val candidates = sources.search(plan.image, 0).filter { doc ->
            doc.collection == "beeldbank" && doc.fields.values.any { Topics.mentions(it, subject) } &&
                imageCaption(doc.title, doc.fields["description"], plan.image) != null
        }.sortedBy { imageCaption(it.title,it.fields["description"],plan.image)?.indexOf(plan.image,ignoreCase=true) }
        for (doc in candidates.take(plan.amount + 5)) {
            val caption = imageCaption(doc.title,doc.fields["description"],plan.image) ?: continue
            val ref = Reference(0,doc.collection,doc.number,caption.take(180))
            val photo = runCatching { photos.find(ref) }.getOrNull() ?: continue
            send(Update("illustration", mapOf("reference" to ref, "url" to photo.url)))
        }
    }
}

// Een losse vermelding verderop kan gaan over wat pas later op die plek stond.
internal fun imageCaption(title: String?, description: String?, term: String): String? {
    val opening = description.orEmpty().split(Regex("""(?i)<br\s*/?>|[.!?]\s"""), limit = 2).first().trim()
    return listOfNotNull(title, opening).firstOrNull { it.contains(term, ignoreCase = true) }
}

/** De tekstredactie ontvangt altijd de originele wens. Een parafrase uit het
 * model mag een onafhankelijk herkende fotowens niet ongeldig maken. */
internal fun parseEdit(request: String, row: tools.jackson.databind.JsonNode): EditPlan {
    val hasText = row.path("tekst").asString("").isNotBlank()
    val remove = row.path("actie").asString("") == "verwijderen"
    val image = row.path("beeld").asString("").trim()
    val general = Regex("""(?i)\b(?:meer|extra|minder)\s+(?:foto['’]?s|afbeeldingen|illustraties)\s*(?:[,.!?]|en\b|$)""")
        .containsMatchIn(request)
    val subject = when {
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
    return EditPlan(if (hasText) request else "", subject, amount, keyword, remove)
}
