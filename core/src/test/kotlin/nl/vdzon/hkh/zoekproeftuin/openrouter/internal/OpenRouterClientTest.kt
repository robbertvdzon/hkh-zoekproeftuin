package nl.vdzon.hkh.zoekproeftuin.openrouter.internal

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonObjectMapper

class OpenRouterClientTest {
    private val json = jacksonObjectMapper()

    @Test
    fun `OpenRouter zet vectoren in invoervolgorde en weigert een dubbele positie`() {
        val client = OpenRouterClient(json, "")
        val reply = """{"data":[{"index":1,"embedding":[0.5]},{"index":0,"embedding":[1]}]}"""
        assertEquals(listOf(listOf(1.0), listOf(0.5)), client.decodeVectors(reply, 2).vectors)
        assertThrows(IllegalStateException::class.java) { client.decodeVectors(reply.replace(":1,", ":0,"), 2) }
        assertThrows(IllegalStateException::class.java) { client.decodeVectors(reply, 3) }
    }

    @Test
    fun `OpenRouter weigert afgekapt resultaat en leest verbruik`() {
        val body = """{"choices":[{"finish_reason":"stop","message":{"content":"{}"}}],
            "usage":{"prompt_tokens":15,"completion_tokens":3}}"""
        val via = OpenRouterClient(json, "")
        assertEquals(3L, via.decode(body).outputTokens)
        assertNull(via.decode(body).costUsd)
        val priced = body.replace("15,", "15,\"cost\":0.000123,")
        assertEquals(java.math.BigDecimal("0.000123"), via.decode(priced).costUsd)
        assertThrows(IllegalStateException::class.java) { via.decode(body.replace("stop","length")) }
    }
}
