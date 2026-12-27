package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.internal.model.Reading
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Alleen serverdata. Vervallen sleutels worden bij het volgende gebruik opgeruimd. */
internal class RecentReadings {
    private val saved = linkedMapOf<String, Reading>()

    @Synchronized
    fun remember(reading: Reading): String {
        expire()
        if (saved.size >= 64) saved.remove(saved.keys.first())
        val key = UUID.randomUUID().toString()
        saved[key] = reading
        return key
    }

    @Synchronized
    fun lookup(key: String, question: String): Reading? {
        expire()
        return saved[key]?.takeIf { it.question == question }
    }

    private fun expire() {
        val now = System.nanoTime()
        saved.values.removeIf { now - it.created >= TimeUnit.MINUTES.toNanos(15) }
    }
}
