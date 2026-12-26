package nl.vdzon.hkh.zoekproeftuin.ontology.internal

import nl.vdzon.hkh.zoekproeftuin.ontology.internal.database.TypeRepository
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.FieldHit
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Hit
import nl.vdzon.hkh.zoekproeftuin.ontology.internal.model.Job
import nl.vdzon.hkh.zoekproeftuin.ontology.model.ArchiveType
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

internal fun validLabel(value: String?) =
    value!=null && value.trim()==value && Regex("[\\p{L}][\\p{L} '’-]{0,69}").matches(value)

@Component
internal class Classification(private val repository: TypeRepository, private val json: ObjectMapper) {
    fun storeFields(sourceId: String, hits: List<FieldHit>) {
        repository.saveFields(sourceId, hits)
    }

    fun types() = repository.types()

    /** Een fout in één treffer mag de andere categorieën niet wissen. Het antwoord blijft lokaal inspecteerbaar. */
    fun apply(job: Job, content: String, offset: Int = 0) {
        val hits = json.readTree(content).path("hits")
        require(hits.isArray)
        val known = types()
        hits.forEachIndexed { index, node ->
            try {
                val hit = json.treeToValue(node,Hit::class.java)
                save(job,hit,known.filter { it.kind==hit.kind })
            } catch (e: tools.jackson.core.JacksonException) {
                repository.invalid(job.id, offset + index + 1, "schema")
            } catch (e: IllegalArgumentException) {
                repository.invalid(job.id, offset + index + 1, e.message?.takeIf { it.matches(Regex("[a-z]+")) } ?: "ongeldig")
            }
        }
    }

    private fun save(job: Job,hit: Hit,known: List<ArchiveType>) {
        val source = requireNotNull(job.source)
        hit.verify(source.text)
        require(!job.flatList || hit.parent == null) { "niveau" }
        val id = resolve(job.id,hit,known)
        val type = known.find { it.id==id }
        val inverse = type?.inverse.orEmpty().any { it.equals(hit.term,true) }
        val reversed = inverse || hit.reversed
        val alias = hit.alias?.takeUnless { reversed || known.owner(it)!=null }
        val evidence = hit.copy(alias = alias, reversed = reversed)
        repository.saveEvidence(job.id, source.id, id, evidence)
    }

    private fun resolve(call: Long, hit: Hit, known: List<ArchiveType>): Long {
        if (hit.id!=null) {
            require(known.any { it.id==hit.id }) { "id" }
            return hit.id
        }
        require(hit.parent==null || known.any { it.id==hit.parent && it.status=="ACTIVE" && it.parent==null }) { "niveau" }
        val name = requireNotNull(hit.name)
        known.owner(name)?.let { return it.id }
        return repository.existingId(hit.kind, name) ?: repository.propose(call, hit)
    }
}

internal fun List<ArchiveType>.owner(name: String) =
    firstOrNull { type -> (type.aliases + type.name).any { it.equals(name,true) } }
