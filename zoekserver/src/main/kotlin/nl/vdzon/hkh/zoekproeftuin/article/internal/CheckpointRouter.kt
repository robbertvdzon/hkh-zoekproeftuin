package nl.vdzon.hkh.zoekproeftuin.article.internal

import nl.vdzon.hkh.zoekproeftuin.article.internal.database.SessionRepository
import nl.vdzon.hkh.zoekproeftuin.article.internal.model.ModelReply
import nl.vdzon.hkh.zoekproeftuin.openrouter.RouterStream
import java.util.UUID
import java.security.MessageDigest
import java.math.BigDecimal

/** Alleen volledig ontvangen modelantwoorden worden binnen dezelfde opdracht hergebruikt. */
internal class CheckpointRouter(private val delegate: RouterStream, private val store: SessionRepository,
                                private val id: UUID) : RouterStream {
    // Een expliciete herkansing binnen dezelfde run moet wél een nieuw antwoord kunnen krijgen.
    private val attempts = java.util.concurrent.ConcurrentHashMap<String,Int>()

    override fun lines(instructions: String, input: String, maxTokens: Int, receive: (String) -> Unit) =
        cached("lines",instructions,input,maxTokens,receive) { delegate.lines(instructions,input,maxTokens,it) }

    override fun fragments(instructions: String, input: String, maxTokens: Int, editorial: Boolean, receive: (String) -> Unit) =
        cached("fragments-$editorial",instructions,input,maxTokens,receive) {
            delegate.fragments(instructions,input,maxTokens,editorial,it)
        }

    private fun cached(kind: String, prompt: String, input: String, limit: Int, receive: (String) -> Unit,
                       run: ((String) -> Unit) -> BigDecimal?): BigDecimal? {
        val bytes = "$kind|$limit|$prompt|$input".toByteArray()
        val digest = "call-" + java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
        val step = digest + "-" + attempts.merge(digest,1,Int::plus)
        val saved = store.read(id,step,ModelReply::class.java)
        if (saved != null) {
            saved.parts.forEach(receive)
            return saved.cost
        }
        val parts = mutableListOf<String>()
        val price = run { parts.add(it); receive(it) }
        store.save(id,step,ModelReply(parts,price))
        return price
    }
}
