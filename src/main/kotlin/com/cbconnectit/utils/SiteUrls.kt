package com.cbconnectit.utils

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * The public frontend URLs the backend advertises in sitemaps and Crawler Pages, built from `CLIENT_URL`
 * (for example `https://cb-connect-it.com`). They follow the frontend's URL model (Frontend #83):
 * `/projects/{slug}` and `/services/{slug}`, with the entity's Canonical Slug.
 */
class SiteUrls(clientUrl: String) {

    val home: String = clientUrl.trim().trimEnd('/')
    val projects: String = "$home/projects"
    val services: String = "$home/services"

    fun project(slug: String): String = "$projects/${encodePathSegment(slug)}"

    fun service(slug: String): String = "$services/${encodePathSegment(slug)}"

    private fun encodePathSegment(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20")
}
