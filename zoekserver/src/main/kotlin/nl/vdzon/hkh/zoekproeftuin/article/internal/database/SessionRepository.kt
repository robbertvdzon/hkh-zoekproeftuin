package nl.vdzon.hkh.zoekproeftuin.article.internal.database

import java.util.UUID
import nl.vdzon.hkh.zoekproeftuin.article.model.Request

/** Privé-opslag op één zoekserver. Sleutels en stapnamen komen uit de servercode. */
internal interface SessionRepository {
    /** Leest een afgeronde stap. Onbekend of verlopen geeft null. */
    fun <T:Any> read(id: UUID, step: String, type: Class<T>): T?
    /** Publiceert de hele stap atomair, of gooit een opslagfout. */
    fun save(id: UUID, step: String, value: Any)
    /** Geeft onderbroken aanvragen terug, oudste eerst. */
    fun pending(): List<Request>
    /** Verwijdert verlopen aanvragen en versies na 24 uur. */
    fun clean()
}
