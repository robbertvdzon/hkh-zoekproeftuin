package nl.vdzon.hkh.zoekproeftuin.extraction.internal.trial

/** Iedere lezer begint bij de eigen collectie en helpt daarna de langste resterende rij. */
internal class ReadingQueue(collections: List<List<Long>>) {
    private val queues = collections.map { ArrayDeque(it) }

    /** Neem de bron uit de rij voordat het lezen begint. Zo krijgt elk document hoogstens één lezer. */
    @Synchronized
    fun next(preferred: Int): Long? {
        val own = queues[preferred]
        if (own.isNotEmpty()) return own.removeFirst()
        return queues.maxByOrNull { it.size }?.removeFirstOrNull()
    }
}
