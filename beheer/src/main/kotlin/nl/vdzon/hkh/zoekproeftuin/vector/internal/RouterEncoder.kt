package nl.vdzon.hkh.zoekproeftuin.vector.internal

import nl.vdzon.hkh.zoekproeftuin.openrouter.OpenRouter
import org.springframework.stereotype.Component
import org.slf4j.LoggerFactory

/** Alleen na expliciete configuratie. Beheer en zoekserver gebruiken dezelfde modelnaam. */
@Component
internal class RouterEncoder(
    private val router: OpenRouter,
    @org.springframework.beans.factory.annotation.Value("\${HKH_SEARCH_EMBEDDING_MODEL:}") val model: String
) {
    fun encode(texts: List<String>, cost: (java.math.BigDecimal?) -> Unit = {}): List<List<Double>> {
        check(model.isNotBlank()) { "Stel het embeddingmodel expliciet in" }
        val result = router.embed(model,texts)
        cost(result.costUsd)
        check(result.vectors.size == texts.size && result.vectors.all { it.size == 1024 })
        LoggerFactory.getLogger(javaClass).info("stap=vector model={} invoer={} kostenUsd={}",
            model,result.inputTokens,result.costUsd)
        return result.vectors
    }
}
