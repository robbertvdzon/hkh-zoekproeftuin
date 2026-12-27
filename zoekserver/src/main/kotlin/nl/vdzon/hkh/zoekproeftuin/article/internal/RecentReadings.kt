package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.internal.database.SessionRepository
import nl.vdzon.hkh.zoekproeftuin.article.internal.model.Reading
import java.util.UUID
import java.util.concurrent.TimeUnit

internal class RecentReadings(private val store: SessionRepository) {
    fun remember(reading: Reading): String {
        val key = UUID.randomUUID()
        store.save(key,"reading",reading)
        return key.toString()
    }

    fun lookup(key: String, question: String): Reading? {
        val id = runCatching { UUID.fromString(key) }.getOrNull() ?: return null
        return store.read(id,"reading",Reading::class.java)?.takeIf {
            it.question == question && System.currentTimeMillis() - it.created < TimeUnit.HOURS.toMillis(24)
        }
    }
}
