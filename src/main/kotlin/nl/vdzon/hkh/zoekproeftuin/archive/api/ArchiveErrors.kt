package nl.vdzon.hkh.zoekproeftuin.archive.api

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*

@RestControllerAdvice(basePackages = ["nl.vdzon.hkh.zoekproeftuin.archive.api", "nl.vdzon.hkh.zoekproeftuin.graph.api"])
internal class ArchiveErrors {
    @ExceptionHandler(IllegalArgumentException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalidSearch() = Unit
}
