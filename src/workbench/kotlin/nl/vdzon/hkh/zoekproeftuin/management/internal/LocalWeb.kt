package nl.vdzon.hkh.zoekproeftuin.management.internal

import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.CorsRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/** Alleen de twee exacte lokale origins van de aparte webapp. CORS is geen authenticatie. */
@Configuration
internal class LocalWeb : WebMvcConfigurer {
    override fun addCorsMappings(registry: CorsRegistry) {
        registry.addMapping("/api/**")
            .allowedOrigins("http://localhost:8600", "http://127.0.0.1:8600")
            .allowedMethods("GET", "POST")
            .allowedHeaders("Content-Type", "X-HKH")
            .exposedHeaders("X-Query-Id")
    }
}
