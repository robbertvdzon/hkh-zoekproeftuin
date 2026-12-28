package nl.vdzon.hkh.zoekproeftuin.archive.model

data class Inventory(val documents: Long, val entities: Long, val facts: Long, val fragments: Long)
data class SyncResult(val available: Int, val changed: Int, val inventory: Inventory)
/** Lege filters selecteren alles. Offset telt vanaf nul, limit ligt tussen 1 en 100. */
data class Search(val text: String, val collection: String, val confidence: String,
                  val predicate: String, val offset: Int, val limit: Int) {
    init {
        require(offset >= 0 && limit in 1..100 && text.length <= 200)
    }
}
/** Eén modelbewering. Target is een lokale entiteit of null bij een waarde of datering. */
data class Fact(
    val document: String, val number: String, val collection: String, val idx: Int,
    val subject: String, val name: String, val predicate: String, val target: String?,
    val value: String, val dating: String, val confidence: String, val reason: String,
    val status: String
)
data class Passage(val fragment: Int, val quote: String, val start: Int, val end: Int)
data class Document(
    val id: String, val collection: String, val number: String, val version: String,
    val model: String, val status: String, val notes: String, val header: String,
    val body: String, val metadata: String
)
/** Document en id vormen samen de sleutel. Owner verwijst naar de bewijsfragmenten. */
data class Node(val document: String, val number: String, val id: String,
                val name: String, val type: String, val owner: String)
data class Edge(val idx: Int, val origin: String, val destination: String,
                val predicate: String, val dating: String, val confidence: String,
                val reason: String = "")
