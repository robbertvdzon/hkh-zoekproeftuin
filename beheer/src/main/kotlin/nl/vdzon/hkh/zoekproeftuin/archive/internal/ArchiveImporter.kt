package nl.vdzon.hkh.zoekproeftuin.archive.internal

import java.util.concurrent.locks.ReentrantLock
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.ImportRepository
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.SnapshotReader
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.SnapshotRepository
import nl.vdzon.hkh.zoekproeftuin.archive.internal.database.model.Snapshot
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate

@Service
internal class ArchiveImporter(
    private val source: SnapshotRepository,
    private val target: ImportRepository,
    private val tx: TransactionTemplate
) {
    private val lock = ReentrantLock()
    private val log = LoggerFactory.getLogger(javaClass)

    /** Eén import tegelijk. Na onderbreking worden al gecommitte groepen overgeslagen. */
    fun synchronize(): Pair<Int, Int> {
        check(lock.tryLock()) { "Import loopt al" }
        try {
            var counts = 0 to 0
            source.readSnapshot { counts = transfer(it) }
            return counts
        } finally {
            lock.unlock()
        }
    }

    private fun transfer(reader: SnapshotReader): Pair<Int, Int> {
        val existing = target.revisions()
        val completed = reader.completed()
        val changed = completed.filter { (id, revision) -> existing[id] != revision }
        log.info("stap=momentopname beschikbaar={} gewijzigd={}", completed.size, changed.size)
        changed.entries.chunked(40).forEach { group ->
            val batch = group.map { reader.read(it.key, it.value) }
            batch.forEach(::validate)
            tx.executeWithoutResult { target.replace(batch) }
            log.info("stap=opgeslagen bronnen={} feiten={}", batch.size, batch.sumOf { it.facts.size })
        }
        return completed.size to changed.size
    }

    /** SQLite telt codepunten. JVM-stringindices tellen UTF-16-eenheden. */
    internal fun validate(source: Snapshot) {
        val owners = source.entities.indices.map { "e$it" } + source.facts.map { "f${it.idx}" }
        require(owners.toSet() == source.evidence.map { it.owner }.toSet())
        val text = source.document.body
        source.evidence.forEach { proof ->
            require(proof.start >= 0 && proof.end > proof.start)
            val start = text.offsetByCodePoints(0, proof.start)
            val end = text.offsetByCodePoints(start, proof.end - proof.start)
            require(text.substring(start, end) == proof.quote)
        }
    }
}
