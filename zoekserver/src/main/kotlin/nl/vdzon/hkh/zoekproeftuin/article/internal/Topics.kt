package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.model.Topic

/** Corrigeer alleen herkenbare straatnamen op één teken afstand. Namen van personen blijven intact. */
internal object Topics {
    private val street = Regex("""(?iu)\b\p{L}{2,}(?:laan|straat|weg|plein|kade|gracht|singel|steeg|dijk|pad|hof|plantsoen)\b""")
    private val word = Regex("""[\p{L}\p{N}]+""")
    private val residence = Regex("""(?i)\b(woon(?:t|de|den)?|wonen|bewoner[s]?|bewoonde[n]?)\b""")
    private val now = Regex("""(?i)\b(wonen|woont|nu|huidige|vandaag)\b""")
    private val chronicle = Regex("""(?i)\b(geschiedenis|historie|ontwikkeling|tijdlijn|ontstaan|verhaal)\b""")
    private val fillers = setOf("wanneer","welk","jaar","hoe","wie","wat","vertel","kun","over","schrijf","geef",
        "door","artikel","meer","heeft","gebouwd","opgericht","bekend","geboren","overleden","geopend","getrouwd",
        "aan","van","wonen","woonde","woonden","woont","bewoners","huidige","vroeger","deze","heeft","daar")

    fun resolve(input: String, labels: List<String>, literal: Boolean): Topic {
        Tenure.detect(input)?.let { return it }
        val residents = residence.containsMatchIn(input)
        val history = chronicle.containsMatchIn(input)
        val streets = labels.flatMap { street.findAll(it).map { m -> m.value } }.distinctBy { it.lowercase() }
        val words = word.findAll(input).filter { it.value.length >= 5 }.toList()
        val known = words.firstOrNull { w -> streets.any { it.equals(w.value,true) } }
        val candidates = words.filterNot { it.value.lowercase() in fillers }.map { token ->
            token to streets.filter { oneEdit(token.value.lowercase(),it.lowercase()) }
        }.firstOrNull { it.second.isNotEmpty() }
        val corrections = if (literal || known != null || (!residents && street.find(input)==null)) emptyList() else candidates?.second.orEmpty()
        val fixed = corrections.singleOrNull()
        val question = if (fixed == null) input else input.replaceRange(candidates!!.first.range,fixed)
        val name = known?.value ?: fixed ?: street.find(question)?.value ?:
            if (candidates != null && (residents || corrections.isNotEmpty())) candidates.first.value else null
        return Topic(question,name,residents,residents && now.containsMatchIn(input),history,corrections)
    }

    fun focus(topic: Topic, terms: List<String>): String? {
        topic.name?.let { return it }
        return terms.filterNot { it in fillers || chronicle.matches(it) || it.length < 3 }.singleOrNull()
    }

    private fun oneEdit(a: String, b: String): Boolean {
        if (a == b || kotlin.math.abs(a.length-b.length)>1) return false
        if (a.length>b.length) return oneEdit(b,a)
        val i = a.commonPrefixWith(b).length
        if (a.length != b.length) return b.removeRange(i,i+1)==a
        return a.substring(i+1)==b.substring(i+1) ||
            (i+1<a.length && a.replaceRange(i,i+2,a.substring(i,i+2).reversed())==b)
    }

    /** Onder meer de schrijfwijzen VV '20, VV20 en VV ’20. */
    fun mentions(text: String, name: String): Boolean {
        fun normalize(s: String) = s.lowercase().replace(Regex("""(?<=\p{L})[ ’‘'.-]+(?=\d)|\s+(?=kerk\b)"""),"")
        return Regex("""(?<![\p{L}\d])${Regex.escape(normalize(name))}(?![\p{L}\d])""").containsMatchIn(normalize(text))
    }
}
