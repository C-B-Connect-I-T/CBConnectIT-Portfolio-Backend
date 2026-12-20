package com.cbconnectit.modules.seo

import com.cbconnectit.domain.models.mediafile.MediaFile
import com.cbconnectit.domain.models.project.Project
import com.cbconnectit.domain.models.service.Service
import com.cbconnectit.utils.Markup.escapeHtml
import com.cbconnectit.utils.Markup.markdownParagraphs
import com.cbconnectit.utils.Markup.safeHttpUrl
import com.cbconnectit.utils.Markup.scriptSafeJson
import com.cbconnectit.utils.Markup.summarize
import com.cbconnectit.utils.SiteUrls
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

private const val SITE_NAME = "C.B. Connect I.T."
private const val SCHEMA_CONTEXT = "https://schema.org"
private const val META_DESCRIPTION_MAX_LENGTH = 160
private const val FIRST_SECTION_HEADING_LEVEL = 2
private const val MAX_HEADING_LEVEL = 6

/**
 * Renders the Crawler Pages: a minimal, script-free HTML document per project or service with the head tags
 * crawlers and link previews read (title, description, canonical, Open Graph, Twitter, JSON-LD) and the content a
 * visitor sees. Every value from the database is escaped for the context it lands in.
 */
class SeoPages(private val siteUrls: SiteUrls) {

    fun project(project: Project): String {
        val canonicalUrl = siteUrls.project(project.slug)
        val description = summarize(project.shortDescription.ifBlank { project.description }, META_DESCRIPTION_MAX_LENGTH)
        val heroImage = project.bannerImage ?: project.image
        val creativeWork = buildJsonObject {
            put("@context", SCHEMA_CONTEXT)
            put("@type", "CreativeWork")
            put("@id", canonicalUrl)
            put("name", project.title)
            put("description", description)
            put("url", canonicalUrl)
            heroImage?.let { put("image", it.url) }
            project.tags.map { it.name }.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
                ?.let { put("keywords", it.joinToString(", ")) }
            put("creator", organization())
        }

        val body = buildString {
            append(breadcrumbNav("Projects", siteUrls.projects))
            append("<main><article>")
            append("<h1>${escapeHtml(project.title)}</h1>")
            project.shortDescription.takeIf { it.isNotBlank() }?.let { append("<p>${escapeHtml(it.trim())}</p>") }
            append(imageHtml(heroImage, project.title))
            append(paragraphsHtml(project.description))
            if (project.tags.isNotEmpty()) {
                append("<h2>Tags</h2><ul>")
                project.tags.forEach { append("<li>${escapeHtml(it.name)}</li>") }
                append("</ul>")
            }
            append(projectLinksHtml(project))
            append("<p><a href=\"${escapeHtml(canonicalUrl)}\">View ${escapeHtml(project.title)} on $SITE_NAME</a></p>")
            append("</article></main>")
        }

        return document(
            PageHead(
                title = project.title,
                description = description,
                canonicalUrl = canonicalUrl,
                ogType = "article",
                image = heroImage,
                jsonLd = listOf(creativeWork, breadcrumbJsonLd("Projects", siteUrls.projects, project.title, canonicalUrl))
            ),
            body
        )
    }

    fun service(service: Service): String {
        val canonicalUrl = siteUrls.service(service.slug)
        val summarySource = service.shortDescription?.takeIf { it.isNotBlank() }
            ?: service.bannerDescription?.takeIf { it.isNotBlank() }
            ?: service.description
        val description = summarize(summarySource, META_DESCRIPTION_MAX_LENGTH)
        val heroImage = service.bannerImage ?: service.image
        val serviceJsonLd = buildJsonObject {
            put("@context", SCHEMA_CONTEXT)
            put("@type", "Service")
            put("@id", canonicalUrl)
            put("name", service.title)
            put("description", description)
            put("url", canonicalUrl)
            heroImage?.let { put("image", it.url) }
            put("provider", organization())
        }

        val body = buildString {
            append(breadcrumbNav("Services", siteUrls.services))
            append("<main><article>")
            append("<h1>${escapeHtml(service.title)}</h1>")
            service.shortDescription?.takeIf { it.isNotBlank() }?.let { append("<p>${escapeHtml(it.trim())}</p>") }
            append(imageHtml(heroImage, service.title))
            service.bannerDescription?.let { append(paragraphsHtml(it)) }
            append(paragraphsHtml(service.description))
            service.extraInfo?.let { append(paragraphsHtml(it)) }
            service.subServices.orEmpty().forEach { append(subServiceHtml(it, FIRST_SECTION_HEADING_LEVEL)) }
            append("<p><a href=\"${escapeHtml(canonicalUrl)}\">View ${escapeHtml(service.title)} on $SITE_NAME</a></p>")
            append("</article></main>")
        }

        return document(
            PageHead(
                title = service.title,
                description = description,
                canonicalUrl = canonicalUrl,
                ogType = "website",
                image = heroImage,
                jsonLd = listOf(serviceJsonLd, breadcrumbJsonLd("Services", siteUrls.services, service.title, canonicalUrl))
            ),
            body
        )
    }

    /** A `noindex` page for an unknown slug, answered with status 404. */
    fun notFound(): String = buildString {
        append("<!DOCTYPE html><html lang=\"en\"><head>")
        append("<meta charset=\"UTF-8\">")
        append("<meta name=\"robots\" content=\"noindex\">")
        append("<title>Page not found | $SITE_NAME</title>")
        append("</head><body>")
        append("<h1>Page not found</h1>")
        append("<p><a href=\"${escapeHtml(siteUrls.home)}\">Go to $SITE_NAME</a></p>")
        append("</body></html>")
    }

    private class PageHead(
        val title: String,
        val description: String,
        val canonicalUrl: String,
        val ogType: String,
        val image: MediaFile?,
        val jsonLd: List<JsonObject>
    )

    private fun document(head: PageHead, body: String): String = buildString {
        val fullTitle = escapeHtml("${head.title} | $SITE_NAME")
        val description = escapeHtml(head.description)
        val canonicalUrl = escapeHtml(head.canonicalUrl)
        val imageUrl = safeHttpUrl(head.image?.url)?.let { escapeHtml(it) }

        append("<!DOCTYPE html><html lang=\"en\"><head>")
        append("<meta charset=\"UTF-8\">")
        append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
        append("<title>$fullTitle</title>")
        append("<meta name=\"description\" content=\"$description\">")
        append("<meta name=\"robots\" content=\"index,follow\">")
        append("<link rel=\"canonical\" href=\"$canonicalUrl\">")
        append("<meta property=\"og:type\" content=\"${head.ogType}\">")
        append("<meta property=\"og:site_name\" content=\"$SITE_NAME\">")
        append("<meta property=\"og:url\" content=\"$canonicalUrl\">")
        append("<meta property=\"og:title\" content=\"$fullTitle\">")
        append("<meta property=\"og:description\" content=\"$description\">")
        imageUrl?.let {
            append("<meta property=\"og:image\" content=\"$it\">")
            head.image?.altText?.takeIf { alt -> alt.isNotBlank() }
                ?.let { alt -> append("<meta property=\"og:image:alt\" content=\"${escapeHtml(alt)}\">") }
        }
        append("<meta name=\"twitter:card\" content=\"${if (imageUrl != null) "summary_large_image" else "summary"}\">")
        append("<meta name=\"twitter:title\" content=\"$fullTitle\">")
        append("<meta name=\"twitter:description\" content=\"$description\">")
        imageUrl?.let { append("<meta name=\"twitter:image\" content=\"$it\">") }
        head.jsonLd.forEach { append("<script type=\"application/ld+json\">${scriptSafeJson(it.toString())}</script>") }
        append("</head><body>")
        append(body)
        append("</body></html>")
    }

    private fun breadcrumbNav(sectionName: String, sectionUrl: String): String =
        "<nav aria-label=\"Breadcrumb\"><a href=\"${escapeHtml(siteUrls.home)}\">$SITE_NAME</a> › " +
            "<a href=\"${escapeHtml(sectionUrl)}\">$sectionName</a></nav>"

    private fun imageHtml(image: MediaFile?, fallbackAlt: String): String {
        val url = safeHttpUrl(image?.url) ?: return ""
        val alt = image?.altText?.takeIf { it.isNotBlank() } ?: fallbackAlt
        return "<img src=\"${escapeHtml(url)}\" alt=\"${escapeHtml(alt)}\">"
    }

    private fun paragraphsHtml(markdown: String): String =
        markdownParagraphs(markdown).joinToString("") { paragraph ->
            "<p>${paragraph.lines().joinToString("<br>") { escapeHtml(it.trim()) }}</p>"
        }

    private fun projectLinksHtml(project: Project): String {
        val links = project.links.mapNotNull { link -> safeHttpUrl(link.url)?.let { link.type.name to it } }
        if (links.isEmpty()) return ""

        val items = links.joinToString("") { (type, url) ->
            val label = if (type == "Unknown") url else "$type: $url"
            "<li><a href=\"${escapeHtml(url)}\" rel=\"nofollow noopener\">${escapeHtml(label)}</a></li>"
        }
        return "<h2>Links</h2><ul>$items</ul>"
    }

    private fun subServiceHtml(subService: Service, headingLevel: Int): String = buildString {
        val level = headingLevel.coerceAtMost(MAX_HEADING_LEVEL)
        append("<section>")
        append("<h$level>${escapeHtml(subService.title)}</h$level>")
        subService.shortDescription?.takeIf { it.isNotBlank() }?.let { append("<p>${escapeHtml(it.trim())}</p>") }
        append(paragraphsHtml(subService.description))
        subService.extraInfo?.let { append(paragraphsHtml(it)) }
        subService.subServices.orEmpty().forEach { append(subServiceHtml(it, headingLevel + 1)) }
        append("</section>")
    }

    private fun organization(): JsonObject = buildJsonObject {
        put("@type", "Organization")
        put("name", SITE_NAME)
        put("url", siteUrls.home)
    }

    private fun breadcrumbJsonLd(sectionName: String, sectionUrl: String, pageName: String, pageUrl: String): JsonObject =
        buildJsonObject {
            put("@context", SCHEMA_CONTEXT)
            put("@type", "BreadcrumbList")
            putJsonArray("itemListElement") {
                listOf(SITE_NAME to siteUrls.home, sectionName to sectionUrl, pageName to pageUrl)
                    .forEachIndexed { index, (name, url) ->
                        addJsonObject {
                            put("@type", "ListItem")
                            put("position", index + 1)
                            put("name", name)
                            put("item", url)
                        }
                    }
            }
        }
}
