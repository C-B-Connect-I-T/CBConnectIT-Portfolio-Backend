package com.cbconnectit.modules.sitemap

import com.cbconnectit.domain.interfaces.IProjectDao
import com.cbconnectit.domain.interfaces.IServiceDao
import com.cbconnectit.domain.models.Environment
import com.cbconnectit.domain.models.service.Service
import com.cbconnectit.plugins.dbTransactionalQuery
import com.cbconnectit.utils.Markup
import com.cbconnectit.utils.SiteUrls
import java.time.LocalDateTime

class SitemapControllerImpl(
    private val projectDao: IProjectDao,
    private val serviceDao: IServiceDao,
    environment: Environment
) : SitemapController {

    private val siteUrls = SiteUrls(environment.clientUrl)

    override suspend fun getProjectsSitemap(): String {
        val projects = dbTransactionalQuery { projectDao.getProjects() }
        return renderUrlset(projects.map { SitemapEntry(siteUrls.project(it.slug), it.updatedAt) })
    }

    override suspend fun getServicesSitemap(): String {
        // Only top-level Services have a page of their own; Sub-Services are shown on their parent's page.
        val services = dbTransactionalQuery { serviceDao.getServices() }
        return renderUrlset(services.map { SitemapEntry(siteUrls.service(it.slug), it.lastModified()) })
    }

    private fun renderUrlset(entries: List<SitemapEntry>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        append("""<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">""").append('\n')
        entries.sortedBy { it.location }.forEach { entry ->
            append("<url>")
            append("<loc>${Markup.escapeXml(entry.location)}</loc>")
            // W3C date only: the stored timestamps carry no time zone, and a day is precise enough for crawlers
            append("<lastmod>${entry.lastModified.toLocalDate()}</lastmod>")
            append("</url>").append('\n')
        }
        append("</urlset>").append('\n')
    }

    private data class SitemapEntry(val location: String, val lastModified: LocalDateTime)
}

/** A Service's page also shows its Sub-Services, so it changes whenever one of them does. */
private fun Service.lastModified(): LocalDateTime =
    (subServices.orEmpty().map { it.lastModified() } + updatedAt).max()

interface SitemapController {
    suspend fun getProjectsSitemap(): String
    suspend fun getServicesSitemap(): String
}
