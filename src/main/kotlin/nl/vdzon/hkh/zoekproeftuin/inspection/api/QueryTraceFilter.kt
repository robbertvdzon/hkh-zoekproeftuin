package nl.vdzon.hkh.zoekproeftuin.inspection.api

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import java.util.UUID
import kotlin.time.TimeSource

/** Koppelt de HTTP-response aan alle logregels op dezelfde requestthread. */
@Component
internal class QueryTraceFilter : OncePerRequestFilter() {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        val queryId = UUID.randomUUID().toString()
        response.setHeader("X-Query-Id", queryId)
        MDC.putCloseable("queryId", queryId).use {
            trace(request, response, chain)
        }
    }

    private fun trace(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        val start = TimeSource.Monotonic.markNow()
        log.info("stap=start methode={}", request.method)
        try {
            chain.doFilter(request, response)
            log.info("stap=klaar status={} duurMs={}", response.status, start.elapsedNow().inWholeMilliseconds)
        } catch (error: Exception) {
            log.error("stap=fout type={} duurMs={}", error.javaClass.simpleName, start.elapsedNow().inWholeMilliseconds)
            throw error
        }
    }
}
