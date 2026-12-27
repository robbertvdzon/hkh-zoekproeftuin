package nl.vdzon.hkh.zoekproeftuin.article.api

import nl.vdzon.hkh.zoekproeftuin.article.ArchiveAnswer
import nl.vdzon.hkh.zoekproeftuin.article.model.Update
import nl.vdzon.hkh.zoekproeftuin.article.api.model.AnswerRequest
import org.springframework.http.HttpStatus.*
import jakarta.servlet.http.HttpServletResponse
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import tools.jackson.databind.ObjectMapper
import java.util.concurrent.Semaphore

@RestController
internal class AnswerController(private val answers: ArchiveAnswer, private val json: ObjectMapper) {
    private val available = Semaphore(2)

    @CrossOrigin(origins=["\${HKH_WEB_ORIGIN:http://localhost:8600}", "http://127.0.0.1:8600"])
    @PostMapping("/api/search/stream",produces=["application/x-ndjson"])
    fun stream(@RequestBody request: AnswerRequest, response: HttpServletResponse,
               @RequestParam(defaultValue="false") literal: Boolean) {
        val question = request.text.trim()
        if (question.length !in 1..200 || question.none { it.isLetterOrDigit() }) throw ResponseStatusException(BAD_REQUEST)
        val adjustment = request.adjustment?.trim()
        if (adjustment != null && (adjustment.length !in 1..600 || request.continuation == null))
            throw ResponseStatusException(BAD_REQUEST)
        if (!available.tryAcquire()) throw ResponseStatusException(TOO_MANY_REQUESTS)
        try {
            response.contentType = "application/x-ndjson"
            response.setHeader("Cache-Control", "no-store, no-transform")
            response.setHeader("X-Accel-Buffering", "no")
            val output = response.outputStream
            fun send(update: Update) = synchronized(output) {
                output.write(json.writeValueAsBytes(update))
                output.write(10)
                response.flushBuffer()
            }
            send(Update("start",true))
            answers.answer(question,literal,request.continuation,adjustment,::send)
            send(Update("done",true))
        } finally {
            available.release()
        }
    }
}
