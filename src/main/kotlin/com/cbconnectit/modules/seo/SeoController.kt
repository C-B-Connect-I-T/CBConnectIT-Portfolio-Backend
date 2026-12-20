package com.cbconnectit.modules.seo

import com.cbconnectit.domain.interfaces.IProjectDao
import com.cbconnectit.domain.interfaces.IServiceDao
import com.cbconnectit.domain.models.Environment
import com.cbconnectit.plugins.dbTransactionalQuery
import com.cbconnectit.utils.SiteUrls

/**
 * Builds the Crawler Pages: server-rendered HTML for the project and service detail pages, which the Kobweb export
 * cannot prerender. nginx sends crawler user agents here; browsers get the frontend as usual.
 */
class SeoControllerImpl(
    private val projectDao: IProjectDao,
    private val serviceDao: IServiceDao,
    environment: Environment
) : SeoController {

    private val pages = SeoPages(SiteUrls(environment.clientUrl))

    // Slug only: the crawler-facing URL is /projects/{slug}, so an id here would only create a duplicate page.
    override suspend fun getProjectPage(slug: String): SeoPage {
        val project = dbTransactionalQuery { projectDao.getProjectBySlug(slug) }
        return project?.let { SeoPage.Found(pages.project(it)) } ?: SeoPage.NotFound(pages.notFound())
    }

    override suspend fun getServicePage(slug: String): SeoPage {
        // Only top-level Services have a page of their own; a Sub-Service is shown on its parent's page.
        val service = dbTransactionalQuery { serviceDao.getServices() }.firstOrNull { it.slug == slug }
        return service?.let { SeoPage.Found(pages.service(it)) } ?: SeoPage.NotFound(pages.notFound())
    }
}

interface SeoController {
    suspend fun getProjectPage(slug: String): SeoPage
    suspend fun getServicePage(slug: String): SeoPage
}

sealed class SeoPage(val html: String) {
    class Found(html: String) : SeoPage(html)
    class NotFound(html: String) : SeoPage(html)
}
