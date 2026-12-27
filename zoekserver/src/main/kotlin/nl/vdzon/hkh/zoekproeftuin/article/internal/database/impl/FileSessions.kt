package nl.vdzon.hkh.zoekproeftuin.article.internal.database.impl

import nl.vdzon.hkh.zoekproeftuin.article.internal.database.SessionRepository
import nl.vdzon.hkh.zoekproeftuin.article.model.Request
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Repository
import tools.jackson.databind.ObjectMapper
import java.nio.file.*
import java.util.UUID
import java.time.Duration
import kotlin.io.path.*

@Repository
internal class FileSessions(private val json: ObjectMapper,
    @Value("\${HKH_SESSION_DIR:\${user.home}/.hkh/search-sessions}") directory: String) : SessionRepository {
    private val root = Path.of(directory).toAbsolutePath().createDirectories()
    private val lifetime = Duration.ofHours(24).toMillis()

    private fun expired(path: Path) = System.currentTimeMillis() - path.getLastModifiedTime().toMillis() >= lifetime

    override fun <T:Any> read(id: UUID, step: String, type: Class<T>): T? {
        val path = root.resolve(id.toString()).resolve(step)
        if (!path.exists() || expired(path)) return null
        return json.readValue(path.readBytes(), type)
    }

    override fun save(id: UUID, step: String, value: Any) {
        val dir = root.resolve(id.toString()).createDirectories()
        val tmp = Files.createTempFile(dir,"save-", ".tmp")
        try {
            tmp.writeBytes(json.writeValueAsBytes(value))
            Files.move(tmp,dir.resolve(step),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)
        } finally {
            tmp.deleteIfExists()
        }
    }

    private fun directories() = root.listDirectoryEntries().filter {
        it.isDirectory(LinkOption.NOFOLLOW_LINKS) && runCatching { UUID.fromString(it.name).toString() == it.name }.getOrDefault(false)
    }

    override fun pending() = directories().filter { it.resolve("request").exists() && !it.resolve("done").exists() }
        .sortedBy { it.resolve("request").getLastModifiedTime() }
        .mapNotNull { read(UUID.fromString(it.name),"request", Request::class.java) }

    override fun clean() {
        for (dir in directories()) {
            val marker = listOf("request","reading").map { dir.resolve(it) }.firstOrNull { it.exists() } ?: continue
            if (expired(marker)) {
                dir.listDirectoryEntries().filter { it.isRegularFile(LinkOption.NOFOLLOW_LINKS) }.forEach { it.deleteIfExists() }
                dir.deleteIfExists()
            }
        }
    }
}
