package nl.vdzon.hkh.zoekproeftuin.graph.internal

private val clubNumber = Regex("(?<=\\p{L})[ ’‘'.-]+(?=\\d)(?!\\d{4})")
private val prefix = Regex("""^(?:r[. ]*k[. ]+)?(?:sint[ -]+|st[. -]+)?""")
private val church = Regex("""[ -]+kerk$""")

/** Alleen bij kerkgebouwen zijn de aanduidingen Sint, St. en R.K. optioneel. */
internal fun searchName(type: String?, label: String): String {
    val name = label.trim().lowercase()
    if (type == "E511") return name.replace(clubNumber, "")
    if (type != "E241") return name
    val short = name.replace(prefix, "").replace(church, "kerk")
    return short.takeIf { it.endsWith("kerk") && it.length > 4 } ?: name
}
