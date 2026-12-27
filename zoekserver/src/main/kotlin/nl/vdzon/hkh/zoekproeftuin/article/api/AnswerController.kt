package nl.vdzon.hkh.zoekproeftuin.article.api

import nl.vdzon.hkh.zoekproeftuin.article.ArchiveAnswer
import nl.vdzon.hkh.zoekproeftuin.article.api.model.AnswerRequest
import org.springframework.http.HttpStatus.*
import jakarta.servlet.http.HttpServletResponse
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import tools.jackson.databind.ObjectMapper
import nl.vdzon.hkh.zoekproeftuin.article.model.Request
import java.util.UUID

@RestController
internal class AnswerController(private val answers: ArchiveAnswer, private val json: ObjectMapper) {


    @CrossOrigin(origins=["\${HKH_WEB_ORIGIN:http://localhost:8600}", "http://127.0.0.1:8600"])
    @PostMapping("/api/search/stream",produces=["application/x-ndjson"])
    fun stream(@RequestBody request: AnswerRequest, response: HttpServletResponse,
               @RequestParam(defaultValue="false") literal: Boolean) {
        val question = request.text.trim()
        if (question.length !in 1..200 || question.none { it.isLetterOrDigit() }) throw ResponseStatusException(BAD_REQUEST)
        val adjustment = request.adjustment?.trim()
        val chat = request.chat?.trim()
        val followup = chat ?: adjustment
        if (chat != null && adjustment != null) throw ResponseStatusException(BAD_REQUEST)
        if (followup != null && (followup.length !in 1..600 || request.continuation == null))
            throw ResponseStatusException(BAD_REQUEST)
        if (request.continuation != null && request.continuation.length != 36) throw ResponseStatusException(BAD_REQUEST)
        val job = Request(request.job ?: UUID.randomUUID(),question,literal,request.continuation,adjustment,chat)
        response.contentType = "application/x-ndjson"
        response.setHeader("Cache-Control", "no-store, no-transform")
        response.setHeader("X-Accel-Buffering", "no")
        try {
            val accepted = answers.follow(job) { update ->
                response.outputStream.write(json.writeValueAsBytes(update))
                response.outputStream.write(10)
                response.flushBuffer()
            }
            if (!accepted) throw ResponseStatusException(TOO_MANY_REQUESTS)
        } catch (_: IllegalArgumentException) {
            throw ResponseStatusException(CONFLICT)
        }
    }
}
