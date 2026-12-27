package nl.vdzon.hkh.zoekserver

import nl.vdzon.hkh.zoekproeftuin.search.Search
import nl.vdzon.hkh.zoekproeftuin.search.api.PublicSearchController
import nl.vdzon.hkh.zoekproeftuin.search.api.model.SearchRequest
import nl.vdzon.hkh.zoekproeftuin.search.model.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class BoundaryTest {
    @Test
    fun `server heeft geen beheer of andere modelroutes`() {
        val loader = javaClass.classLoader
        for (path in listOf("codex/Codex", "openai/OpenAi", "management/api/ManagementController",
            "vector/internal/LocalEncoder", "search/api/SearchController", "source/internal/TrialImporter")) {
            assertNull(loader.getResource("nl/vdzon/hkh/zoekproeftuin/$path.class"))
        }
        assertNull(loader.getResource("static/werkbank.html"))
    }

    @Test
    fun `alleen openbare velden gaan naar de website`() {
        val search = object : Search {
            override fun search(query: SearchQuery): SearchResult {
                val hit = Hit(12, 1.0, "interne score")
                val doc = DocumentInfo("test","01","Club",listOf("intern"),emptyList(),"bron",emptyMap())
                return SearchResult(emptyList(),listOf(Ranking("combined", listOf(hit))),mapOf(12L to doc),0,null)
            }
        }
        assertEquals(mapOf("hits" to listOf(mapOf("title" to "Club", "number" to "01",
            "collection" to "test", "snippet" to "bron"))), PublicSearchController(search).find(SearchRequest("club")))
    }
}
