package com.cbconnectit.modules.sitemap

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

private const val SITEMAP_CACHE_CONTROL = "public, max-age=3600"

/**
 * Sitemaps are served from the root, not under `/api`: a sitemap may only list URLs at or below its own path,
 * and nginx proxies these two paths of the public site to the backend.
 */
fun Route.sitemapRouting(sitemapController: SitemapController) {
    get("/sitemap-projects.xml") {
        call.respondSitemap(sitemapController.getProjectsSitemap())
    }

    get("/sitemap-services.xml") {
        call.respondSitemap(sitemapController.getServicesSitemap())
    }
}

private suspend fun ApplicationCall.respondSitemap(xml: String) {
    response.header(HttpHeaders.CacheControl, SITEMAP_CACHE_CONTROL)
    respondText(text = xml, contentType = ContentType.Application.Xml.withCharset(Charsets.UTF_8))
}
