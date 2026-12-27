package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

/** Iedere lezer begint bij de eigen collectie en helpt daarna de langste resterende rij.
 * De optionele grens geldt voor de hele groep, inclusief nog lopende en mislukte pogingen. */
internal class ReadingQueue(collections: List<List<Long>>, limit: Int? = null) {
    private val queues = collections.map { ArrayDeque(it) }
    private var remaining = limit ?: Int.MAX_VALUE

    init {
        require(remaining > 0)
    }

    /** Neem de bron en het bijbehorende budget in één stap uit de rij. */
    @Synchronized
    fun next(preferred: Int): Long? {
        if (remaining == 0) return null
        val id = queues[preferred].removeFirstOrNull()
            ?: queues.maxByOrNull { it.size }?.removeFirstOrNull()
            ?: return null
        remaining--
        return id
    }

    @Synchronized
    fun reachedLimit(): Boolean = remaining == 0 && queues.any { it.isNotEmpty() }
}
