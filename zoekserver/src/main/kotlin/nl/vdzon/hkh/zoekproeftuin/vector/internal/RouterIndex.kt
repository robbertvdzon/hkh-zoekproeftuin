package nl.vdzon.hkh.zoekproeftuin.vector.internal

import nl.vdzon.hkh.zoekproeftuin.openrouter.OpenRouter
import nl.vdzon.hkh.zoekproeftuin.source.TrialSources
import nl.vdzon.hkh.zoekproeftuin.vector.VectorIndex
import nl.vdzon.hkh.zoekproeftuin.vector.internal.database.impl.PublishedVectors
import nl.vdzon.hkh.zoekproeftuin.vector.model.*
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

/** Eén OpenRouter-aanroep per vraag, uitsluitend voor een complete index van hetzelfde model. */
@Component
internal class RouterIndex(
    private val sources: TrialSources,
    private val vectors: PublishedVectors,
    private val router: OpenRouter,
    @Value("\${hkh.search.embedding-model}") private val model: String
) : VectorIndex {
    override fun build(): IndexState = error("De zoekserver schrijft geen index")

    override fun status(): IndexState {
        val ids = sources.currentIds()
        val ready = if (model.isBlank()) emptySet() else vectors.indexed(model)
        return IndexState(ids.size, ids.count(ready::contains), model, false)
    }

    override fun search(query: String) = searchWithCost(query) {}

    override fun searchWithCost(query: String, cost: (java.math.BigDecimal?) -> Unit): List<VectorHit> {
        val ids = sources.currentIds()
        if (ids.isEmpty() || model.isBlank()) return emptyList()
        check(vectors.indexed(model).containsAll(ids))
        val result = router.embed(model, listOf(query))
        cost(result.costUsd)
        val vector = result.vectors.single()
        require(vector.size == 1024)
        return vectors.nearest(model, ids, vector)
    }
}
