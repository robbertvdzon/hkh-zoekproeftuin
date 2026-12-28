package nl.vdzon.hkh.zoekproeftuin.codex.internal

import nl.vdzon.hkh.zoekproeftuin.codex.Codex
import nl.vdzon.hkh.zoekproeftuin.codex.model.CodexAnswer
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
internal class CodexCli(
    private val json: ObjectMapper,
    @Value("\${hkh.codex.executable:codex}") private val executable: String
) : Codex {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun complete(model: String, instructions: String, text: String): CodexAnswer? {
        require(model.matches(Regex("[a-zA-Z0-9][a-zA-Z0-9._-]*")))
        val dir = Files.createTempDirectory("hkh-codex-")
        try {
            val login = run(dir, listOf("login", "status"), "", 15)
            if (login?.trim() != "Logged in using ChatGPT") return pause("login")
            val input = json.writeValueAsString(mapOf("bron" to text))
            val events = run(dir, arguments(model), "$instructions\n$input", 540)
            return events?.let(::decode) ?: pause("geen_voltooid_antwoord")
        } catch (e: Exception) {
            if (e is InterruptedException) Thread.currentThread().interrupt()
            return pause(e.javaClass.simpleName)
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    private fun arguments(model: String) = listOf(
        "exec", "--ephemeral", "--ignore-user-config", "--ignore-rules", "--skip-git-repo-check",
        "--sandbox", "read-only", "--json", "-c", "forced_login_method=\"chatgpt\"",
        "-c", "features.shell_tool=false", "-c", "web_search=\"disabled\"", "-m", model, "-"
    )

    private fun run(dir: Path, args: List<String>, input: String, seconds: Long): String? {
        val file = dir.resolve("output").toFile()
        val command = ProcessBuilder(listOf(executable) + args).directory(dir.toFile())
        command.environment().keys.retainAll(setOf("HOME", "PATH", "CODEX_HOME", "TMPDIR", "LANG", "USER"))
        command.redirectOutput(file)
        if (args.first() == "login") command.redirectErrorStream(true)
        else command.redirectError(ProcessBuilder.Redirect.DISCARD)
        val process = command.start()
        try {
            process.outputStream.bufferedWriter().use { it.write(input) }
            if (!process.waitFor(seconds, TimeUnit.SECONDS)) return null
            if (process.exitValue() != 0) {
                val reason = when {
                    args.first() == "login" -> "login"
                    Regex("usage.limit|rate.limit|quota", RegexOption.IGNORE_CASE).containsMatchIn(file.readText()) -> "limiet"
                    else -> "cli_exit"
                }
                log.warn("stap=codex_exit reden={} exit={}", reason, process.exitValue())
                return null
            }
            return file.readText()
        } finally {
            if (process.isAlive) {
                process.descendants().forEach { it.destroyForcibly() }
                process.destroyForcibly()
            }
        }
    }

    private fun decode(events: String): CodexAnswer? {
        var answer: String? = null
        for (line in events.lineSequence().filter { it.isNotBlank() }) {
            val event = json.readTree(line)
            val item = event.path("item")
            when (event.path("type").asString()) {
                "turn.failed" -> return null
                // Bij herstel van een onderbroken stream kan alsnog turn.completed volgen.
                "error" -> log.warn("stap=codex_stream_onderbroken")
                "item.completed" -> if (item.path("type").asString() == "agent_message") {
                    answer = item.path("text").asString()
                }
                "turn.completed" -> {
                    val usage = event.path("usage")
                    return CodexAnswer(answer ?: return null, usage.get("input_tokens")?.asLong(),
                        usage.get("output_tokens")?.asLong(), usage.get("cached_input_tokens")?.asLong())
                }
            }
        }
        return null
    }

    private fun pause(reason: String): Nothing? {
        log.warn("stap=codex_gepauzeerd reden={}", reason)
        return null
    }
}
