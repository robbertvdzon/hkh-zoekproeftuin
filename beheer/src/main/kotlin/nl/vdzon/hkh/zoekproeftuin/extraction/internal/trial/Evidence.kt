package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

import nl.vdzon.hkh.zoekproeftuin.extraction.internal.model.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

/** Bij meerdere vindplaatsen blijft de locatie onbekend. We gokken geen offsets. */
internal class Evidence(private val fields: Map<String,String>) {
    fun check(reading: Reading, types: Map<String,String>): CheckedReading {
        require(reading.summary.isNotBlank() && reading.compressed.isNotBlank())
        val keys = reading.entities.map { it.key }.toSet()
        require(keys.size == reading.entities.size && keys.none(String::isBlank))
        reading.entities.forEach { require(it.name.isNotBlank() && it.type.isNotBlank()) }
        reading.claims.forEach {
            require(it.roles.isNotEmpty() && keys.containsAll(it.roles.keys))
            require(it.text.isNotBlank() && it.type.isNotBlank() && it.roles.values.none(String::isBlank))
        }
        reading.entities.forEach { validateType(it.type, types, "E") }
        reading.claims.forEach {
            validateType(it.type, types, "GR")
            require(!it.type.equals("kenmerk", ignoreCase = true))
            if (it.type.startsWith("@")) require(it.type.drop(1).isNotBlank() && !it.value.isNullOrBlank())
            require(it.quotes.any(String::isNotBlank))
        }
        val quotes = reading.entities.map { it.quotes } + reading.claims.map { it.quotes } + reading.stories.map { it.quotes }
        val proofs = quotes.distinct().associateWith(::checkQuotes)
        val photo = titledPhoto(reading)
        val claims = reading.claims.map { claim ->
            val proof = proofs.getValue(claim.quotes)
            when {
                proof.status == "volledig" -> proof
                photo != null && photo.key in claim.roles && photo.name in claim.quotes ->
                    withPhotoTitle(claim.quotes, photo.name)
                else -> checkEvent(claim,proof)
            }
        }
        val entities = reading.entities.associate { entity ->
            val original = proofs.getValue(entity.quotes)
            val proof = if (entity == photo) withPhotoTitle(entity.quotes, entity.name)
                else contextualProof(entity, original, reading, claims)
            entity.key to proof
        }
        return CheckedReading(reading, proofs, types, claims, entities)
    }

    /** In de beeldbank kan de straat ook de fototitel zijn. Alleen de foto zelf
     * en claims met die foto als deelnemer mogen de titel als vindplaats gebruiken. */
    private fun titledPhoto(reading: Reading): NamedEntity? {
        val title = fields["title"]?.takeIf { it.isNotBlank() && it == fields["street"] } ?: return null
        return reading.entities.singleOrNull { it.name == title }
            ?.takeIf { it.type == "E144" && it.quotes == listOf(title) }
    }

    private fun withPhotoTitle(quotes: List<String>, title: String): Proof =
        locateAll(quotes) { if (it == title) LocatedQuote("title", 0, title.length, title) else locate(it) }

    /** Alleen een letterlijk herhaalde naam mag de unieke vindplaats van zijn eigen claim lenen.
     * Dezelfde naam voor meerdere personen of meerdere vindplaatsen blijft onzeker. */
    private fun contextualProof(entity: NamedEntity, original: Proof, reading: Reading, claims: List<Proof>): Proof {
        val name = entity.name
        if (original.status != "ontbreekt" || entity.quotes != listOf(name) || name.length < 5) return original
        if (reading.entities.count { it.name.equals(name, ignoreCase = true) } != 1) return original
        val context = reading.claims.indices
            .filter { entity.key in reading.claims[it].roles }
            .map { claims[it] }
            .filter { it.status == "volledig" }
            .flatMap { it.passages }
            .filter { name in it.quote }
            .distinct()
            .singleOrNull() ?: return original
        val proof = Proof(listOf(context), "volledig")
        return if (verifiedMentions(name, proof) == 1) proof else original
    }

    /** Een gedeelde geboorte- en overlijdensplaats is alleen eenduidig voor een
     * gedateerde gebeurtenis. Entiteiten en andere beweringen houden hun eigen bewijs. */
    private fun checkEvent(claim: Assertion, original: Proof): Proof {
        val prefix = when (claim.type) {
            "G078" -> "birth"
            "G164" -> "death"
            else -> return original
        }
        val place = fields["birth_place"]?.takeIf { it.isNotBlank() } ?: return original
        if (fields["death_place"] != place || place !in claim.quotes) return original
        val date = fields["${prefix}_date"]?.takeIf { it.isNotBlank() } ?: return original
        if (claim.time != date || original.passages.none {
            it.column_name == "${prefix}_date" && it.quote == date
        }) return original
        return locateAll(claim.quotes) { quote ->
            if (quote == place) LocatedQuote("${prefix}_place",0,place.length,place) else locate(quote)
        }
    }

    // Een nieuw tekstlabel blijft een voorstel. Een code moet in de juiste lijst staan.
    private fun validateType(type: String, types: Map<String, String>, allowed: String) {
        require(type == type.trim())
        if (type in types) require(type.first() in allowed)
        else require(!type.matches(Regex("[a-zA-Z]+[0-9]+")))
        if (allowed == "E") require(!type.startsWith("@") && type != "Gaat over")
    }

    fun checkQuotes(quotes: List<String>): Proof = locateAll(quotes,::locate)

    private fun locateAll(quotes: List<String>, locator: (String) -> LocatedQuote?): Proof {
        val fragments = quotes.flatMap(::splitName)
        val passages = fragments.mapNotNull(locator)
        val state = when {
            passages.isEmpty() -> "ontbreekt"
            passages.size == fragments.size -> "volledig"
            else -> "onvolledig"
        }
        return Proof(passages, state)
    }

    // Een samengestelde weergavenaam is geen letterlijk citaat uit één veld.
    private fun splitName(quote: String): List<String> {
        val first = fields["first_names"]
        val last = fields["surname"]
        if (first != null && last != null && quote == "$first $last") return listOf(first, last)
        return listOf(quote)
    }

    private fun locate(quote: String): LocatedQuote? {
        if (quote.isBlank()) return null
        val exact = fields.filterValues { it == quote }
        // Titel en thema zijn beide cataloguslabels. Bewaar één letterlijke vindplaats
        // in de titel. Velden met een eigen rol, zoals geboorteplaats, vallen hier buiten.
        if (exact.keys == setOf("title", "theme")) return LocatedQuote("title", 0, quote.length, quote)
        exact.entries.singleOrNull()?.let {
            return LocatedQuote(it.key, 0, quote.length, quote)
        }
        return fields.mapNotNull { (column, field) ->
            val start = field.indexOf(quote)
            if (start < 0) null else LocatedQuote(column, start, start + quote.length, quote)
        }.singleOrNull()?.takeIf { fields.getValue(it.column_name).lastIndexOf(quote) == it.start }
    }
}

internal fun exactDate(text: String?): LocalDate? {
    if (text == null) return null
    return listOf("d-M-uuuu", "d MMMM uuuu", "uuuu-MM-dd").firstNotNullOfOrNull { pattern ->
        val format = DateTimeFormatter.ofPattern(pattern, Locale.forLanguageTag("nl")).withResolverStyle(ResolverStyle.STRICT)
        runCatching { LocalDate.parse(text.trim().lowercase(), format) }.getOrNull()
    }
}

/** Ondergrens uit uniek gelokaliseerde naamvermeldingen. Tel overlappende citaten maar één keer.
 * Een naam die alleen uit losse velden is samengesteld heeft geen letterlijke telling. */
internal fun verifiedMentions(name: String, proof: Proof): Int? {
    val pattern = Regex("""(?<![\p{L}\p{N}])${Regex.escape(name)}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
    return proof.passages.flatMap { passage ->
        pattern.findAll(passage.quote).map { passage.column_name to passage.start + it.range.first }
    }.distinct().size.takeIf { it > 0 }
}

/** Leg de technische aanleiding voor controle vast. Een menselijke beoordeling blijft apart herkenbaar. */
internal fun reviewReason(proof: String, confidence: String, proposal: Boolean, modality: String = "gesteld"): String? =
    buildList {
        if (proof != "volledig") add("bewijs $proof")
        if (confidence != "hoog") add("zekerheid $confidence")
        if (proposal) add("nieuw typevoorstel")
        if (modality != "gesteld") add("modaliteit $modality")
    }.joinToString(", ").takeIf { it.isNotEmpty() }
