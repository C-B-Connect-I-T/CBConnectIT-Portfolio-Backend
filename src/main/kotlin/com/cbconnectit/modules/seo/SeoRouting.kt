package com.cbconnectit.modules.seo

import com.cbconnectit.plugins.statuspages.ErrorInvalidParameters
import com.cbconnectit.utils.ParamConstants
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

private const val SEO_CACHE_CONTROL = "public, max-age=3600"

/**
 * Crawler Pages, outside `/api`. nginx rewrites `/projects/{slug}` and `/services/{slug}` to these routes for
 * crawler user agents only.
 */
fun Route.seoRouting(seoController: SeoController) {
    route("seo") {
        get("/projects/{${ParamConstants.SLUG_KEY}}") {
            call.respondSeoPage(seoController.getProjectPage(call.getSlug()))
        }

        get("/services/{${ParamConstants.SLUG_KEY}}") {
            call.respondSeoPage(seoController.getServicePage(call.getSlug()))
        }
    }
}

private fun ApplicationCall.getSlug(): String = parameters[ParamConstants.SLUG_KEY] ?: throw ErrorInvalidParameters

private suspend fun ApplicationCall.respondSeoPage(page: SeoPage) {
    when (page) {
        is SeoPage.Found -> response.header(HttpHeaders.CacheControl, SEO_CACHE_CONTROL)
        is SeoPage.NotFound -> response.status(HttpStatusCode.NotFound)
    }
    respondText(text = page.html, contentType = ContentType.Text.Html.withCharset(Charsets.UTF_8))
}
